package com.attribio.sdk.scheduler;

import java.util.concurrent.Callable;
import java.util.concurrent.Future;


public interface ThreadExecutor {
    void submit(Runnable task);
    void teardown();
}
