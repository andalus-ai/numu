package tech.kayys.numou.reliability.adapter.postgres;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the exact production lease SQL using independent PostgreSQL connections. */
@Testcontainers(disabledWithoutDocker = true)
class PgScopeLeaseStoreIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("numou_reliability")
            .withUsername("numou")
            .withPassword("numou");

    @BeforeEach
    void migrateLatestSchema() {
        flyway().clean();
        flyway().migrate();
    }

    @Test
    void upgradesAnExistingV102InstallationToTheScopeLeaseSchema() throws Exception {
        flyway(MigrationVersion.fromVersion("102")).clean();
        flyway(MigrationVersion.fromVersion("102")).migrate();
        try (Connection connection = connection()) {
            assertThat(hasTable(connection, "platform_scope_lease")).isFalse();
        }

        flyway().migrate();
        try (Connection connection = connection()) {
            assertThat(hasTable(connection, "platform_scope_lease")).isTrue();
        }
    }

    @Test
    void onlyOneIndependentOwnerAcquiresAnUnexpiredScope() throws Exception {
        String scope = "tenant:" + UUID.randomUUID() + ":kitchen:board:1";
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
            Future<Long> first = workers.submit(() -> acquireAfterBarrier(scope, ready, start));
            Future<Long> second = workers.submit(() -> acquireAfterBarrier(scope, ready, start));
            ready.await();
            start.countDown();
            long firstToken = first.get();
            long secondToken = second.get();
            assertThat((firstToken > 0 ? 1 : 0) + (secondToken > 0 ? 1 : 0)).isEqualTo(1);
        }
    }

    @Test
    void releaseAndReacquireAlwaysAdvanceTheFencingToken() throws Exception {
        String scope = "tenant:" + UUID.randomUUID() + ":resource:42";
        UUID ownerA = UUID.randomUUID();
        UUID leaseA = UUID.randomUUID();
        long first = acquire(scope, ownerA, leaseA, Duration.ofSeconds(10));
        assertThat(first).isEqualTo(1L);
        assertThat(release(scope, ownerA, leaseA, first)).isEqualTo(1);

        long second = acquire(scope, UUID.randomUUID(), UUID.randomUUID(), Duration.ofSeconds(10));
        assertThat(second).isEqualTo(2L);
    }

    @Test
    void expiredOwnerCannotRenewOrReleaseSuccessor() throws Exception {
        String scope = "tenant:" + UUID.randomUUID() + ":resource:43";
        UUID firstOwner = UUID.randomUUID();
        UUID firstLease = UUID.randomUUID();
        long first = acquire(scope, firstOwner, firstLease, Duration.ofMillis(150));
        Thread.sleep(250);

        UUID secondOwner = UUID.randomUUID();
        UUID secondLease = UUID.randomUUID();
        long second = acquire(scope, secondOwner, secondLease, Duration.ofSeconds(10));
        assertThat(second).isEqualTo(first + 1);
        assertThat(renew(scope, firstOwner, firstLease, first, Duration.ofSeconds(10))).isZero();
        assertThat(release(scope, firstOwner, firstLease, first)).isZero();
        assertThat(release(scope, secondOwner, secondLease, second)).isEqualTo(1);
    }

    @Test
    void renewalDoesNotResurrectAnExpiredLease() throws Exception {
        String scope = "tenant:" + UUID.randomUUID() + ":resource:44";
        UUID owner = UUID.randomUUID();
        UUID lease = UUID.randomUUID();
        long token = acquire(scope, owner, lease, Duration.ofMillis(100));
        Thread.sleep(180);
        assertThat(renew(scope, owner, lease, token, Duration.ofSeconds(10))).isZero();
    }

    private long acquireAfterBarrier(String scope, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await();
        return acquire(scope, UUID.randomUUID(), UUID.randomUUID(), Duration.ofSeconds(10));
    }

    private long acquire(String scope, UUID owner, UUID lease, Duration ttl) throws SQLException {
        try (Connection connection = connection();
             PreparedStatement statement = prepare(connection, PgScopeLeaseStore.ACQUIRE,
                     scope, owner, lease, ttl.toMillis())) {
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? rows.getLong("fencing_token") : 0;
            }
        }
    }

    private int renew(String scope, UUID owner, UUID lease, long token, Duration ttl) throws SQLException {
        try (Connection connection = connection();
             PreparedStatement statement = prepare(connection, PgScopeLeaseStore.RENEW,
                     scope, owner, lease, token, ttl.toMillis())) {
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? 1 : 0;
            }
        }
    }

    private int release(String scope, UUID owner, UUID lease, long token) throws SQLException {
        try (Connection connection = connection();
             PreparedStatement statement = prepare(connection, PgScopeLeaseStore.RELEASE, scope, owner, lease, token)) {
            return statement.executeUpdate();
        }
    }

    private Flyway flyway() {
        return flyway(null);
    }

    private Flyway flyway(MigrationVersion target) {
        var configuration = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .cleanDisabled(false);
        if (target != null) configuration.target(target);
        return configuration.load();
    }

    private static boolean hasTable(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT to_regclass('public." + table + "')")) {
            return rows.next() && rows.getString(1) != null;
        }
    }

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    /** Bind PostgreSQL $n placeholders in their declared parameter order. */
    private static PreparedStatement prepare(Connection connection, String sql, Object... parameters)
            throws SQLException {
        var matcher = java.util.regex.Pattern.compile("\\$(\\d+)").matcher(sql);
        var jdbcSql = new StringBuffer();
        var parameterIndexes = new java.util.ArrayList<Integer>();
        while (matcher.find()) {
            parameterIndexes.add(Integer.parseInt(matcher.group(1)) - 1);
            matcher.appendReplacement(jdbcSql, "?");
        }
        matcher.appendTail(jdbcSql);
        PreparedStatement statement = connection.prepareStatement(jdbcSql.toString());
        for (int i = 0; i < parameterIndexes.size(); i++) {
            statement.setObject(i + 1, parameters[parameterIndexes.get(i)]);
        }
        return statement;
    }
}
