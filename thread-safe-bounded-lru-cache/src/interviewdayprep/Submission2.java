package interviewdayprep;

import java.util.concurrent.atomic.AtomicReference;

public class Submission2 {

}

class TokenBucketRateLimiter {
    private final int bucketCapacity;
    private final long nanosPerToken; // Nanos required to generate 1 token
    private final AtomicReference<State> stateRef;

    // Immutable state snapshot
    private static class State {
        final long tokens;
        final long lastRefillNanos;

        State(long tokens, long lastRefillNanos) {
            this.tokens = tokens;
            this.lastRefillNanos = lastRefillNanos;
        }
    }

    public TokenBucketRateLimiter(int initialTokens, int refillRatePerMin, int bucketCapacity) {
        this.bucketCapacity = bucketCapacity;

        // Convert rate per minute to nanoseconds per token
        // 1 min = 60,000,000,000 nanoseconds
        double tokensPerNano = (double) refillRatePerMin / (60.0 * 1_000_000_000.0);
        this.nanosPerToken = (long) (1.0 / tokensPerNano);

        long now = System.nanoTime();
        State initialState = new State(Math.min(initialTokens, bucketCapacity), now);
        this.stateRef = new AtomicReference<>(initialState);
    }

    public boolean allowRequest(int numTokens) {
        if (numTokens > bucketCapacity) {
            return false; // Fast path rejection
        }

        while (true) {
            State currentState = stateRef.get();
            long now = System.nanoTime();
            long elapsedNanos = now - currentState.lastRefillNanos;

            // Calculate new tokens accrued (integer division handles rounding naturally)
            long generatedTokens = elapsedNanos / nanosPerToken;

            long updatedTokens = currentState.tokens;
            long newRefillTime = currentState.lastRefillNanos;

//            if (generatedTokens > 0) {
//                updatedTokens = Math.min(bucketCapacity, currentState.tokens + generatedTokens);
//                // Advance lastRefillNanos only by the time spent generating whole tokens
//                newRefillTime = currentState.lastRefillNanos + (generatedTokens * nanosPerToken);
//            }
            if (generatedTokens > 0) {
                // 1. Calculate max tokens needed to fill bucket
                long tokensToFill = bucketCapacity - currentState.tokens;

                // 2. Cap generatedTokens to avoid giant multiplications
                long effectiveGenerated = Math.min(generatedTokens, tokensToFill);

                updatedTokens = currentState.tokens + effectiveGenerated;

                if (updatedTokens >= bucketCapacity) {
                    // Bucket is full — reset baseline to 'now' to prevent time drift/overflow
                    newRefillTime = now;
                } else {
                    // Advance baseline proportionally for exact fractional preservation
                    newRefillTime = currentState.lastRefillNanos + (effectiveGenerated * nanosPerToken);
                }
            }

            // Check if enough tokens exist
            if (updatedTokens < numTokens) {
                return false;
            }

            // Consume tokens
            long remainingTokens = updatedTokens - numTokens;
            State newState = new State(remainingTokens, newRefillTime);

            // CAS operation
            if (stateRef.compareAndSet(currentState, newState)) {
                return true;
            }
            // If CAS fails, loop retries atomically with the new updated state
        }
    }
}