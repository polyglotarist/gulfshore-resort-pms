package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.SendReceiptRequest;
import com.gulfshore.pms.dto.response.ReceiptSentResponse;

public interface ReceiptDeliveryService {

    /** Emails or texts the receipt of a delivered order, to the guest's own address unless another is given. */
    ReceiptSentResponse send(Long orderId, SendReceiptRequest request);
}
