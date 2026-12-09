package com.anike.contactcenter.supervisor.api;

import java.util.UUID;

/**
 * @param waitSeconds time spent waiting at the moment the snapshot was taken; the client
 *                    decides when to turn the wait bar red
 */
public record WaitingChatView(UUID chatId, String requiredSkill, int priority, long waitSeconds) {
}
