package com.chatsphere.message.repository;

import java.util.UUID;

public interface ReceiptSummaryView {

    UUID getMessageId();

    long getDeliveredCount();

    long getReadCount();
}
