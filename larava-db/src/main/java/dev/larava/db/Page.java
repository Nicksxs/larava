package dev.larava.db;

import java.util.List;

/**
 * Paginated query result returned by {@link QueryBuilder#paginate(int, int)}.
 */
public record Page<T>(
        List<T> data,
        long total,
        int perPage,
        int currentPage,
        int lastPage
) {
    public static <T> Page<T> of(List<T> data, long total, int page, int perPage) {
        int lastPage = Math.max(1, (int) Math.ceil((double) total / perPage));
        return new Page<>(data, total, perPage, page, lastPage);
    }
}
