package tokenbucketratelimiter;

import java.util.concurrent.atomic.AtomicReference;

public class LockFreeTokenBucket {
    private final double maxCapacity;
    private final double refillRatePerMs;
    private final AtomicReference<State> state;

    // Immutable state snapshot for CAS updates
    private static class State {
        final double tokens;
        final long lastRefillTimestamp;

        State(double tokens, long lastRefillTimestamp) {
            this.tokens = tokens;
            this.lastRefillTimestamp = lastRefillTimestamp;
        }
    }

    public LockFreeTokenBucket(int initialTokens, int tokenRefreshRatePerMinute) {
        this.maxCapacity = 5.0 * tokenRefreshRatePerMinute;
        this.refillRatePerMs = (double) tokenRefreshRatePerMinute / (60.0 * 1000.0);
        this.state = new AtomicReference<>(new State(initialTokens, System.currentTimeMillis()));
    }

    public boolean allowRequest(int tokensRequested) {
        while (true) {
            long now = System.currentTimeMillis();
            State current = state.get();

            long elapsed = Math.max(0, now - current.lastRefillTimestamp);
            // Lazy refill calculation
            double refreshedTokens = Math.min(maxCapacity, current.tokens + (elapsed * refillRatePerMs));

            if (refreshedTokens < tokensRequested) {
                return false; // Not enough tokens
            }

            // Attempt lock-free state transition
            State next = new State(refreshedTokens - tokensRequested, now);
            if (state.compareAndSet(current, next)) {
                return true;
            }
            // If CAS fails, loop retries atomically without blocking threads
        }
    }
}
