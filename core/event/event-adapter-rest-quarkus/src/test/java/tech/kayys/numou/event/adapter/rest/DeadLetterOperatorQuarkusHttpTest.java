package tech.kayys.numou.event.adapter.rest;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.application.service.DeadLetterReplayService;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;

@QuarkusTest
class DeadLetterOperatorQuarkusHttpTest {
    private static final String RECORD = "kdlq-cluster-topic-0-17";
    private static final String BASE = "/internal/operations/events/dead-letters";

    @Inject
    DeadLetterOperatorTestBeans beans;

    @BeforeEach
    void resetComposition() {
        beans.reset();
    }

    @Test
    @TestSecurity(user = "operator-7", roles = {"platform-operations"})
    void authenticatedOperatorCanInspectThroughHttpAndUsesTrustedTenantAndPrincipal() {
        when(beans.inspection().inspect(DeadLetterOperatorTestBeans.testTenant(), "operator-7", RECORD))
                .thenReturn(Uni.createFrom().item(Optional.of(capture())));

        given()
                .when().get(BASE + "/" + RECORD)
                .then()
                .statusCode(200)
                .header("Cache-Control", equalTo("no-store"))
                .header("Pragma", equalTo("no-cache"))
                .body("deadLetterRecordId", equalTo(RECORD))
                .body("tenantId", equalTo(DeadLetterOperatorTestBeans.testTenant().toString()))
                .body("payload", equalTo("original-payload"));

        verify(beans.inspection()).inspect(DeadLetterOperatorTestBeans.testTenant(), "operator-7", RECORD);
    }

    @Test
    @TestSecurity(user = "reader-2", roles = {"event-reader"})
    void authenticatedNonOperatorCannotInspectAndApplicationServiceIsNotCalled() {
        given()
                .when().get(BASE + "/" + RECORD)
                .then()
                .statusCode(403);

        verifyNoInteractions(beans.inspection(), beans.replay());
    }

    @Test
    @TestSecurity(user = "operator-7", roles = {"platform-operations"})
    void replayReturnsAcceptedAndNeverAcceptsCallerSuppliedPayload() {
        when(beans.replay().replay(DeadLetterOperatorTestBeans.testTenant(), "operator-7",
                RECORD, "recover after outage"))
                .thenReturn(Uni.createFrom().item(Optional.of(
                        new DeadLetterReplayService.ReplayResult(
                                DeadLetterReplayService.ReplayStatus.PUBLISHED, 2))));

        given()
                .contentType(ContentType.JSON)
                .body("{\"reason\":\"recover after outage\"}")
                .when().post(BASE + "/" + RECORD + "/replay")
                .then()
                .statusCode(202)
                .header("Cache-Control", equalTo("no-store"))
                .header("Pragma", equalTo("no-cache"))
                .body("recordId", equalTo(RECORD))
                .body("status", equalTo("PUBLISHED"))
                .body("attempt", equalTo(2));

        verify(beans.replay()).replay(DeadLetterOperatorTestBeans.testTenant(), "operator-7",
                RECORD, "recover after outage");
    }

    @Test
    @TestSecurity(user = "operator-7", roles = {"platform-operations"})
    void replayReturnsOkWhenCaptureWasAlreadyPublished() {
        when(beans.replay().replay(DeadLetterOperatorTestBeans.testTenant(), "operator-7",
                RECORD, "verify prior publication"))
                .thenReturn(Uni.createFrom().item(Optional.of(
                        new DeadLetterReplayService.ReplayResult(
                                DeadLetterReplayService.ReplayStatus.ALREADY_PUBLISHED, 2))));

        given()
                .contentType(ContentType.JSON)
                .body("{\"reason\":\"verify prior publication\"}")
                .when().post(BASE + "/" + RECORD + "/replay")
                .then()
                .statusCode(200)
                .body("status", equalTo("ALREADY_PUBLISHED"));
    }

    @Test
    @TestSecurity(user = "operator-7", roles = {"platform-operations"})
    void replayReturnsConflictWhenAnotherReplayLeaseIsActive() {
        when(beans.replay().replay(DeadLetterOperatorTestBeans.testTenant(), "operator-7",
                RECORD, "operator retry"))
                .thenReturn(Uni.createFrom().item(Optional.of(
                        new DeadLetterReplayService.ReplayResult(
                                DeadLetterReplayService.ReplayStatus.IN_PROGRESS, 3))));

        given()
                .contentType(ContentType.JSON)
                .body("{\"reason\":\"operator retry\"}")
                .when().post(BASE + "/" + RECORD + "/replay")
                .then()
                .statusCode(409)
                .header("Cache-Control", equalTo("no-store"))
                .body("status", equalTo("IN_PROGRESS"));
    }

    @Test
    @TestSecurity(user = "operator-7", roles = {"platform-operations"})
    void unknownTenantScopedCaptureReturnsNotFound() {
        when(beans.inspection().inspect(DeadLetterOperatorTestBeans.testTenant(), "operator-7", RECORD))
                .thenReturn(Uni.createFrom().item(Optional.empty()));

        given()
                .when().get(BASE + "/" + RECORD)
                .then()
                .statusCode(404);
    }

    @Test
    @TestSecurity(user = "operator-7", roles = {"platform-operations"})
    void blankReplayReasonReturnsBadRequestBeforeApplicationService() {
        given()
                .contentType(ContentType.JSON)
                .body("{\"reason\":\"   \"}")
                .when().post(BASE + "/" + RECORD + "/replay")
                .then()
                .statusCode(400);

        verifyNoInteractions(beans.replay());
    }

    @Test
    @TestSecurity(user = "operator-7", roles = {"platform-operations"})
    void missingTrustedTenantContextFailsClosedBeforeApplicationService() {
        beans.clearTenant();

        given()
                .when().get(BASE + "/" + RECORD)
                .then()
                .statusCode(403);

        verifyNoInteractions(beans.inspection(), beans.replay());
    }

    @Test
    @TestSecurity(user = "operator-7", roles = {"platform-operations"})
    void applicationAuthorizationFailureIsMappedToForbidden() {
        when(beans.inspection().inspect(DeadLetterOperatorTestBeans.testTenant(), "operator-7", RECORD))
                .thenReturn(Uni.createFrom().failure(new SecurityException("internal policy detail")));

        given()
                .when().get(BASE + "/" + RECORD)
                .then()
                .statusCode(403)
                .body("code", equalTo("forbidden"));
    }

    private static CapturedDeadLetter capture() {
        return new CapturedDeadLetter(RECORD, "cluster-a", "orders.v1", 0, 17,
                DeadLetterOperatorTestBeans.testTenant(), "order.created", "original-payload",
                "handler failed", "IllegalStateException", Instant.parse("2026-12-04T00:00:00Z"));
    }
}
