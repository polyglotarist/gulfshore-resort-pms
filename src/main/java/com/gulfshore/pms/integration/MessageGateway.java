package com.gulfshore.pms.integration;

/** Sends emails and text messages to guests. */
public interface MessageGateway {

    void sendEmail(String to, String subject, String body);

    /** @param to a mobile number in international format, e.g. +12395550142 */
    void sendText(String to, String body);

    /** True when messages are only pretended to be sent, so screens can say so. */
    boolean simulated();
}
