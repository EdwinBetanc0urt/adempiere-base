package org.solop.process;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import io.grpc.Context;

class ParallelWorkersTest {

	private static final ThreadLocal<String> SESSION = new ThreadLocal<>();
	private static final Context.Key<String> GRPC_SESSION = Context.key("session");
	private static final List<Integer> INVOICES = IntStream.range(0, 60).boxed().collect(Collectors.toList());

	/** Same idea as the pool where Sabana runs a process. */
	private static class SessionWorker extends ForkJoinWorkerThread {
		SessionWorker(ForkJoinPool pool) {
			super(pool);
		}

		@Override
		protected void onStart() {
			super.onStart();
			SESSION.set("client=1000000");
		}
	}

	@AfterEach
	void clearSession() {
		SESSION.remove();
	}

	@Test
	void keepsThreadLocalSessionInsideCallerPool() throws Exception {
		Set<String> sessions = ConcurrentHashMap.newKeySet();
		AtomicInteger done = new AtomicInteger();
		ForkJoinPool pool = new ForkJoinPool(4, SessionWorker::new, null, false);
		try {
			pool.submit(() -> {
				ParallelWorkers.forEach("Test", INVOICES, id -> {
					pause();
					sessions.add(String.valueOf(SESSION.get()));
					done.incrementAndGet();
				});
				return null;
			}).get();
		} finally {
			pool.shutdown();
		}
		assertEquals(Collections.singleton("client=1000000"), sessions);
		assertEquals(INVOICES.size(), done.get());
	}

	@Test
	void keepsGrpcSessionFromPlainThread() throws Exception {
		Set<String> sessions = ConcurrentHashMap.newKeySet();
		Set<String> threads = ConcurrentHashMap.newKeySet();
		Context.current().withValue(GRPC_SESSION, "client=1000000").call(() -> {
			ParallelWorkers.forEach("Test", INVOICES, id -> {
				pause();
				sessions.add(String.valueOf(GRPC_SESSION.get()));
				threads.add(Thread.currentThread().getName());
			});
			return null;
		});
		assertEquals(Collections.singleton("client=1000000"), sessions);
		assertTrue(threads.size() > 1, "expected several threads: " + threads);
		assertTrue(threads.stream().allMatch(name -> name.startsWith("Test-Worker-")), threads.toString());
	}

	@Test
	void doesNotReuseCommonPool() throws Exception {
		Set<String> threads = ConcurrentHashMap.newKeySet();
		CompletableFuture.runAsync(() -> {
			try {
				ParallelWorkers.forEach("Test", INVOICES, id -> threads.add(Thread.currentThread().getName()));
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}, ForkJoinPool.commonPool()).get();
		assertTrue(!threads.isEmpty() && threads.stream().allMatch(name -> name.startsWith("Test-Worker-")),
				threads.toString());
	}

	@Test
	void handledFailureDoesNotStopTheRest() throws Exception {
		AtomicInteger ok = new AtomicInteger();
		AtomicInteger failed = new AtomicInteger();
		ParallelWorkers.forEach("Test", INVOICES, id -> {
			try {
				if (id == 7) {
					throw new IllegalStateException("invoice " + id);
				}
				pause();
				ok.incrementAndGet();
			} catch (Exception e) {
				failed.incrementAndGet();
			}
		});
		assertEquals(INVOICES.size() - 1, ok.get());
		assertEquals(1, failed.get());
	}

	private static void pause() {
		try {
			Thread.sleep(5);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
