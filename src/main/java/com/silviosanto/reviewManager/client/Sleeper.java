package com.silviosanto.reviewManager.client;

import java.time.Duration;

/** Attesa tra due tentativi: è un'interfaccia così i test non aspettano davvero. */
@FunctionalInterface
public interface Sleeper {
    void sleep(Duration duration) throws InterruptedException;
}
