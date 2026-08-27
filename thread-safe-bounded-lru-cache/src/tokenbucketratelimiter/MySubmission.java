package tokenbucketratelimiter;

import java.util.concurrent.atomic.AtomicReference;

public class MySubmission {
    private final double refillRatePerMs;
    private final double maxCapacity;
    private final AtomicReference<State> stateRef;

    private static class State {
        private final double tokens;
        private final long lastRefillTimestamp;

        State(double tokens, long lastRefillTimestamp){
            this.tokens = tokens;
            this.lastRefillTimestamp = lastRefillTimestamp;
        }
    }

    public MySubmission(int initialTokens, int tokenRefillRatePerMinute){
            State curState = new State((double) initialTokens, System.currentTimeMillis());
            this.stateRef = new AtomicReference<>(curState);
            this.refillRatePerMs = ((double) tokenRefillRatePerMinute) / (60.0*1000.0);
            this.maxCapacity = tokenRefillRatePerMinute * 5;
    }

    public boolean allowRequest(int numTokens){
        while(true) {
            long now = System.currentTimeMillis();
            State currentState = stateRef.get();
            long elapsedTimeMs = Math.max(0, now - currentState.lastRefillTimestamp);

            double refilledTokenValue = Math.min(maxCapacity, currentState.tokens + elapsedTimeMs * refillRatePerMs);

            if(refilledTokenValue < numTokens)
                return false;

            double remainingTokens = refilledTokenValue - numTokens;
            State newState = new State(remainingTokens, now);
            //Attempt CAS update
            if (stateRef.compareAndSet(currentState, newState)) {
                return true;
            }
            // If CAS fails (another thread updated stateRef), retry loop with fresh currentState
        }
    }
}
