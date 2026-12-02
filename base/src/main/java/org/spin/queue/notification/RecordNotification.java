/******************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                       *
 * This program is free software; you can redistribute it and/or modify it    *
 * under the terms version 2 of the GNU General Public License as published   *
 * by the Free Software Foundation. This program is distributed in the hope   *
 * that it will be useful, but WITHOUT ANY WARRANTY; without even the implied *
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.           *
 * See the GNU General Public License for more details.                       *
 * You should have received a copy of the GNU General Public License along    *
 * with this program; if not, write to the Free Software Foundation, Inc.,    *
 * 59 Temple Place, Suite 330, Boston, MA 02111-1307 USA.                     *
 * For the text or an alternative of this public license, you may reach us    *
 * Copyright (C) 2003-Present E.R.P. Consultores y Asociados, C.A.            *
 * All Rights Reserved.                                                       *
 *****************************************************************************/
package org.spin.queue.notification;

import org.compiere.model.MClient;
import org.compiere.model.PO;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;
import org.spin.queue.util.QueueLoader;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.logging.Level;

/**
 * Adds a User Defined notification about a record to the system notification queue ({@link DefaultNotifier}).
 * Each recipient receives it on the channels set in its notification type (e-mail, note, social media / mobile
 * push). When the notification is linked to a record ({@code AD_Queue.AD_Table_ID} / {@code Record_ID}), the note
 * keeps the link and the mobile push can open that record.
 * <p>
 * The notification is queued in the transaction of the source record, so it is rolled back with it and it is not
 * dispatched before the commit. A failure is only logged: a notification never blocks the business operation.
 */
public final class RecordNotification {

	private static final CLogger log = CLogger.getCLogger(RecordNotification.class);

	private RecordNotification() {
	}

	/**
	 * Queue a notification for the users.
	 * @param source record that triggers the notification: gives the context, transaction and organization
	 * @param userIds recipients ({@code AD_User_ID}); ids &lt;= 0 and duplicates are ignored
	 * @param subject title (description of the queue entry)
	 * @param text message
	 * @param linkedRecord record the notification is about, or null when it must not be linked (e.g. deleted)
	 * @return true when the notification was queued
	 */
	public static boolean queue(PO source, Collection<Integer> userIds, String subject, String text, PO linkedRecord) {
		if (source == null || userIds == null) {
			return false;
		}
		Set<Integer> recipients = new LinkedHashSet<>();
		userIds.stream()
			.filter(userId -> userId != null && userId > 0)
			.forEach(recipients::add)
		;
		if (recipients.isEmpty()) {
			return false;
		}
		try {
			DefaultNotifier notifier = (DefaultNotifier) QueueLoader.getInstance()
				.getQueueManager(DefaultNotifier.QUEUETYPE_DefaultNotifier)
				.withContext(source.getCtx())
				.withTransactionName(source.get_TrxName())
				.withOrganizationId(source.getAD_Org_ID())
			;
			notifier.clearMessage()
				.withApplicationType(DefaultNotifier.DefaultNotificationType_UserDefined)
				.withUserId(Env.getAD_User_ID(source.getCtx()))
				.withText(text)
				.withDescription(subject)
			;
			recipients.forEach(notifier::addRecipient);
			if (linkedRecord != null) {
				notifier.withEntity(linkedRecord);
			}
			notifier.addToQueue();
			return true;
		} catch (Exception e) {
			log.log(Level.WARNING, "Notification could not be queued for " + source, e);
			return false;
		}
	}

	/**
	 * Language of the notification texts: the language of the client, or the session language when the client has
	 * none.
	 * @param source record that triggers the notification
	 * @return AD_Language
	 */
	public static String getLanguage(PO source) {
		String language = MClient.get(source.getCtx(), source.getAD_Client_ID()).get_ValueAsString("AD_Language");
		if (Util.isEmpty(language, true)) {
			language = Env.getAD_Language(source.getCtx());
		}
		return language;
	}

	/**
	 * Text of a message ({@code AD_Message}) in the notification language, formatted with the arguments.
	 * @param source record that triggers the notification
	 * @param message AD_Message value
	 * @param args arguments of the message, if any
	 * @return translated text
	 */
	public static String getMessage(PO source, String message, Object... args) {
		String language = getLanguage(source);
		if (args == null || args.length == 0) {
			return Msg.getMsg(language, message);
		}
		return Msg.getMsg(language, message, args);
	}
}
