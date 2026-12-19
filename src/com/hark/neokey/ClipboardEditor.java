package com.hark.neokey;

/** Main-thread binding between an async paste request and its originating editor. */
final class ClipboardEditor<T> {
    private long generation;
    private boolean active;

    void start() { generation++; active = true; }
    void finish() { generation++; active = false; }

    Ticket<T> capture(T connection) {
        return active && connection != null ? new Ticket<>(generation, connection) : null;
    }

    T resolve(Ticket<T> ticket, T current) {
        return active && ticket != null && ticket.generation == generation && ticket.connection == current
                ? ticket.connection : null;
    }

    static final class Ticket<T> {
        private final long generation;
        private final T connection;

        private Ticket(long generation, T connection) {
            this.generation = generation;
            this.connection = connection;
        }
    }
}
