/******************************************************************************
 * Product: ADempiere ERP & CRM Smart Business Solution                       *
 * Copyright (C) 2006-2017 ADempiere Foundation, All Rights Reserved.         *
 * This program is free software, you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * or (at your option) any later version.                                     *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY, without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program, if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * or via info@adempiere.net                                                  *
 * or https://github.com/adempiere/adempiere/blob/develop/license.html        *
 *****************************************************************************/

package org.solop.process;

import java.util.Collection;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinTask;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Runs one task per element in parallel, keeping in every thread the session
 * of the user who started the process.
 */
final class ParallelWorkers
{
	private ParallelWorkers()
	{
	}

	/**
	 * Runs the task once per item and returns when all of them are done. The
	 * task must handle its own exceptions so one failure does not stop the rest.
	 * <p>
	 * The session can live in the gRPC context or in thread locals set by the
	 * server on the threads of its own pool. The first one is attached to each
	 * task; the second one is only kept by staying in the caller's pool. The
	 * common pool is shared and carries no session, so it is never reused.
	 * @param threadPrefix name prefix for the threads of a new pool
	 * @param items elements to process
	 * @param task work to do with each element
	 */
	static <T> void forEach(String threadPrefix, Collection<T> items, Consumer<? super T> task) throws Exception
	{
		if (items.isEmpty()) {
			return;
		}
		final io.grpc.Context grpcCtx = io.grpc.Context.current();
		final Runnable loop = () -> items.parallelStream()
				.forEach(item -> grpcCtx.wrap(() -> task.accept(item)).run());

		ForkJoinPool callerPool = ForkJoinTask.getPool();
		if (callerPool != null && callerPool != ForkJoinPool.commonPool()) {
			loop.run();
			return;
		}

		// DB-bound work: 2 x cores, named worker threads.
		int parallelism = Math.max(4, Runtime.getRuntime().availableProcessors() * 2);
		final AtomicInteger threadNo = new AtomicInteger();
		ForkJoinPool pool = new ForkJoinPool(parallelism,
				p -> {
					ForkJoinWorkerThread t = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(p);
					t.setName(threadPrefix + "-Worker-" + threadNo.getAndIncrement());
					return t;
				},
				null, false);
		try {
			pool.submit(loop).get();
		} finally {
			pool.shutdown();
		}
	}
}
