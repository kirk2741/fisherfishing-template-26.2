package com.neko.autofisher;

import java.util.concurrent.ThreadLocalRandom;

public final class FishingController {
    public enum State { DISABLED, CASTING, WAITING_FOR_FISH, WAITING_FOR_GREEN, COOLDOWN }

    private State state = State.DISABLED;
    private long stateStartMs;
    private long cooldownEndMs;
    private long pausedAtMs;
    private FishingConfig.Settings config;

    public void toggle() {
        if (isEnabled()) {
            disable();
            return;
        }
        config = FishingConfig.reload();
        state = State.CASTING;
        stateStartMs = System.currentTimeMillis();
        cooldownEndMs = 0;
        pausedAtMs = 0;
        NekoFisherFishing.LOGGER.info("[Auto Fisher] ON");
    }

    public void disable() {
        if (state != State.DISABLED) NekoFisherFishing.LOGGER.info("[Auto Fisher] OFF");
        state = State.DISABLED;
        stateStartMs = cooldownEndMs = pausedAtMs = 0;
    }

    public boolean isEnabled() { return state != State.DISABLED; }
    public State getState() { return state; }

    public void pause() {
        if (isEnabled() && pausedAtMs == 0) pausedAtMs = System.currentTimeMillis();
    }

    public void resume() {
        if (pausedAtMs == 0) return;
        long pausedFor = Math.max(0, System.currentTimeMillis() - pausedAtMs);
        stateStartMs += pausedFor;
        if (cooldownEndMs != 0) cooldownEndMs += pausedFor;
        pausedAtMs = 0;
    }

    public void tick(boolean hudVisible, boolean insideGreen, boolean hookPresent, Runnable cast, Runnable catchFish) {
        if (!isEnabled() || pausedAtMs != 0) return;
        long now = System.currentTimeMillis();
        switch (state) {
            case CASTING -> {
                if (!hookPresent) {
                    cast.run();
                    NekoFisherFishing.LOGGER.info("[Auto Fisher] Cast requested");
                }
                setState(State.WAITING_FOR_FISH, now);
            }
            case WAITING_FOR_FISH, WAITING_FOR_GREEN -> {
                if (hudVisible && insideGreen) {
                    performCatch(now, catchFish);
                    break;
                }
                if (hudVisible && state == State.WAITING_FOR_FISH) setState(State.WAITING_FOR_GREEN, now);
                long timeoutSeconds = state == State.WAITING_FOR_GREEN
                        ? config.minigameTimeoutSeconds : config.waitingTimeoutSeconds;
                if (now - stateStartMs >= timeoutSeconds * 1000L) {
                    if (!hookPresent) setState(State.CASTING, now);
                    else {
                        stateStartMs = now;
                        NekoFisherFishing.LOGGER.debug("[Auto Fisher] Hook still deployed; continuing to wait");
                    }
                }
            }
            case COOLDOWN -> {
                if (now >= cooldownEndMs && !hookPresent) setState(State.CASTING, now);
            }
            default -> { }
        }
    }

    private void performCatch(long now, Runnable catchFish) {
        catchFish.run();
        FishingConfig.Settings settings = FishingConfig.get();
        int delayMs = ThreadLocalRandom.current().nextInt(settings.minCatchDelayMs, settings.maxCatchDelayMs + 1);
        cooldownEndMs = now + delayMs;
        setState(State.COOLDOWN, now);
        NekoFisherFishing.LOGGER.info("[Auto Fisher] Catch triggered, random cooldown={}ms", delayMs);
    }

    private void setState(State newState, long now) {
        if (state == newState) return;
        NekoFisherFishing.LOGGER.debug("[Auto Fisher] State: {} -> {}", state, newState);
        state = newState;
        stateStartMs = now;
    }
}
