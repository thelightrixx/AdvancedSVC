package de.lightrixx.advancedsvc.store;

import java.util.concurrent.*;

/** Eine begrenzte Schreibwarteschlange hält Datei-I/O vom Serverthread fern. */
public final class AdvancedSVCAuftraege implements AutoCloseable {
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(64), task -> { var thread = new Thread(task, "AdvancedSVC-Speicher"); thread.setDaemon(true); return thread; }, new ThreadPoolExecutor.AbortPolicy());
    public <T> CompletableFuture<T> ausfuehren(Callable<T> task) {
        var future = new CompletableFuture<T>();
        try { executor.execute(() -> { try { future.complete(task.call()); } catch (Throwable failure) { future.completeExceptionally(failure); } }); }
        catch (RejectedExecutionException failure) { future.completeExceptionally(failure); }
        return future;
    }
    public int wartend() { return executor.getQueue().size(); }
    @Override public void close() throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(15, TimeUnit.SECONDS)) throw new IllegalStateException("Voice-Speicheraufträge laufen noch; Datenordner vor erneutem Start erhalten.");
    }
}
