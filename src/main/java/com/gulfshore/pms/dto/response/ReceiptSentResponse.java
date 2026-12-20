package com.gulfshore.pms.dto.response;

import com.gulfshore.pms.enums.ReceiptChannel;

/**
 * A receipt that went out. The address is masked, because outlet staff may send receipts without seeing a guest's
 * contact details. When simulated, nothing left the building and the message is only a preview.
 */
public record ReceiptSentResponse(ReceiptChannel channel, String sentTo, String message, boolean simulated) {
}
