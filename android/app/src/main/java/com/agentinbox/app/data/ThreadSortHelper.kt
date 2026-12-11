package com.agentinbox.app.data

enum class ThreadSortOrder {
    RECENT,
    UNREAD_FIRST,
    MOST_MESSAGES
}

fun sortThreads(
    threads: List<ThreadSummary>,
    order: ThreadSortOrder
): List<ThreadSummary> {
    val comparator = when (order) {
        ThreadSortOrder.RECENT ->
            compareByDescending<ThreadSummary> { it.pinned }
                .thenByDescending { it.updatedAt }
        ThreadSortOrder.UNREAD_FIRST ->
            compareByDescending<ThreadSummary> { it.pinned }
                .thenByDescending { it.unread }
                .thenByDescending { it.updatedAt }
        ThreadSortOrder.MOST_MESSAGES ->
            compareByDescending<ThreadSummary> { it.pinned }
                .thenByDescending { it.messageCount }
                .thenByDescending { it.updatedAt }
    }
    return threads.sortedWith(comparator)
}

fun nextSortOrder(current: ThreadSortOrder): ThreadSortOrder {
    return when (current) {
        ThreadSortOrder.RECENT -> ThreadSortOrder.UNREAD_FIRST
        ThreadSortOrder.UNREAD_FIRST -> ThreadSortOrder.MOST_MESSAGES
        ThreadSortOrder.MOST_MESSAGES -> ThreadSortOrder.RECENT
    }
}