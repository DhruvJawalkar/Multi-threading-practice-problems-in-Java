package tokenbucketratelimiter;

public class TokenBucketRateLimiter {
    private final double maxBucketSize;
    private final double tokensPerMs; // Refill rate converted to tokens/ms
    private double curTokenCount;
    private long lastRefillTime;

    public TokenBucketRateLimiter(int initialTokens, int tokenRefreshRatePerMinute) {
        this.maxBucketSize = 5.0 * tokenRefreshRatePerMinute;
        this.curTokenCount = initialTokens;
        // Convert tokens per minute to tokens per millisecond
        this.tokensPerMs = (double) tokenRefreshRatePerMinute / (60.0 * 1000.0);
        this.lastRefillTime = System.currentTimeMillis();
    }

    public synchronized boolean allowRequest(int numTokens) {
        long now = System.currentTimeMillis();
        long elapsedMs = Math.max(0, now - lastRefillTime);

        // Calculate continuous refill and cap at maxBucketSize
        curTokenCount = Math.min(maxBucketSize, curTokenCount + (elapsedMs * tokensPerMs));
        lastRefillTime = now;

        if (curTokenCount >= numTokens) {
            curTokenCount -= numTokens;
            return true;
        }

        return false;
    }
}