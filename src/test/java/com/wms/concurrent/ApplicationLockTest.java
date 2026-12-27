
package com.wms.concurrent;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationLockTest {

    private static final long TIMEOUT_SECONDS = 3;

    @Test
    void shouldAllowMultipleReadersConcurrently() throws Exception {
        ApplicationLock lock = new ApplicationLock();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch readersEntered = new CountDownLatch(2);
        CountDownLatch releaseReaders = new CountDownLatch(1);

        try {
            Future<?> firstReader = executor.submit(() ->
                    lock.read(() -> {
                        readersEntered.countDown();
                        await(releaseReaders);
                    }));

            Future<?> secondReader = executor.submit(() ->
                    lock.read(() -> {
                        readersEntered.countDown();
                        await(releaseReaders);
                    }));

            assertTrue(
                    readersEntered.await(
                            TIMEOUT_SECONDS,
                            TimeUnit.SECONDS),
                    "Both readers should enter concurrently");

            releaseReaders.countDown();

            firstReader.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            secondReader.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

        } finally {
            releaseReaders.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void shouldBlockWriterWhileReaderHoldsLock() throws Exception {
        ApplicationLock lock = new ApplicationLock();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch readerEntered = new CountDownLatch(1);
        CountDownLatch releaseReader = new CountDownLatch(1);
        CountDownLatch writerAttempted = new CountDownLatch(1);
        CountDownLatch writerAcquired = new CountDownLatch(1);

        try {
            Future<?> reader = executor.submit(() ->
                    lock.read(() -> {
                        readerEntered.countDown();
                        await(releaseReader);
                    }));

            assertTrue(
                    readerEntered.await(
                            TIMEOUT_SECONDS,
                            TimeUnit.SECONDS));

            Future<?> writer = executor.submit(() -> {
                writerAttempted.countDown();

                lock.write(writerAcquired::countDown);
            });

            assertTrue(
                    writerAttempted.await(
                            TIMEOUT_SECONDS,
                            TimeUnit.SECONDS));

            assertFalse(
                    writerAcquired.await(
                            150,
                            TimeUnit.MILLISECONDS),
                    "Writer must wait while a reader holds the lock");

            releaseReader.countDown();

            reader.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            writer.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

            assertEquals(0, writerAcquired.getCount());

        } finally {
            releaseReader.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void shouldBlockReaderWhileWriterHoldsLock() throws Exception {
        ApplicationLock lock = new ApplicationLock();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch writerEntered = new CountDownLatch(1);
        CountDownLatch releaseWriter = new CountDownLatch(1);
        CountDownLatch readerAttempted = new CountDownLatch(1);
        CountDownLatch readerAcquired = new CountDownLatch(1);

        try {
            Future<?> writer = executor.submit(() ->
                    lock.write(() -> {
                        writerEntered.countDown();
                        await(releaseWriter);
                    }));

            assertTrue(
                    writerEntered.await(
                            TIMEOUT_SECONDS,
                            TimeUnit.SECONDS));

            Future<?> reader = executor.submit(() -> {
                readerAttempted.countDown();

                lock.read(readerAcquired::countDown);
            });

            assertTrue(
                    readerAttempted.await(
                            TIMEOUT_SECONDS,
                            TimeUnit.SECONDS));

            assertFalse(
                    readerAcquired.await(
                            150,
                            TimeUnit.MILLISECONDS),
                    "Reader must wait while a writer holds the lock");

            releaseWriter.countDown();

            writer.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            reader.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);

            assertEquals(0, readerAcquired.getCount());

        } finally {
            releaseWriter.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void shouldReleaseLockWhenOperationThrowsException() {
        ApplicationLock lock = new ApplicationLock();

        assertThrows(
                IllegalStateException.class,
                () -> lock.write(() -> {
                    throw new IllegalStateException("Test failure");
                }));

        assertDoesNotThrow(() ->
                lock.write(() -> {
                    // The lock must be available after the exception.
                }));
    }

    @Test
    void shouldAllowWriterToAcquireReadLockReentrantly() {
        ApplicationLock lock = new ApplicationLock();

        assertDoesNotThrow(() ->
                lock.write(() ->
                        lock.read(() -> {
                            // Write-to-read lock acquisition is supported.
                        })));
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new AssertionError(
                        "Timed out waiting for latch");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();

            throw new AssertionError(
                    "Test thread was interrupted",
                    exception);
        }
    }
}
