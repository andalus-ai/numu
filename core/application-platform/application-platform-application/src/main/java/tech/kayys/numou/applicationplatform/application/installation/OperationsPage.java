package tech.kayys.numou.applicationplatform.application.installation;

import java.util.List;
import java.util.Objects;

/** One bounded keyset page. A null nextCursor means the result set is exhausted. */
public record OperationsPage<T>(List<T> items, OperationsPageCursor nextCursor) {
    public OperationsPage {
        items = List.copyOf(Objects.requireNonNull(items, "items"));
    }

    public boolean hasMore() { return nextCursor != null; }
}
