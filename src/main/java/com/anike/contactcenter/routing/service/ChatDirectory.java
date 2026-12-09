package com.anike.contactcenter.routing.service;

import java.util.UUID;

/**
 * Read-side contract for other modules. Implementations must throw
 * {@link com.anike.contactcenter.common.error.NotFoundException} for an unknown chat.
 */
public interface ChatDirectory {

    ChatSnapshot require(UUID chatId);
}
