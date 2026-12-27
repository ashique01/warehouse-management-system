
package com.wms.concurrent;

import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/**
 * Coordinates concurrent access to shared application state.
 */
public final class ApplicationLock {

    private final ReentrantReadWriteLock lock =
            new ReentrantReadWriteLock(true);

    public <T> T read(Supplier<T> operation) {
        lock.readLock().lock();

        try {
            return operation.get();
        } finally {
            lock.readLock().unlock();
        }
    }

    public void read(Runnable operation) {
        lock.readLock().lock();

        try {
            operation.run();
        } finally {
            lock.readLock().unlock();
        }
    }

    public <T> T write(Supplier<T> operation) {
        lock.writeLock().lock();

        try {
            return operation.get();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void write(Runnable operation) {
        lock.writeLock().lock();

        try {
            operation.run();
        } finally {
            lock.writeLock().unlock();
        }
    }
}
