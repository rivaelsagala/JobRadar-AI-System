package com.agentai.lokerradar.notify;

/** Delivery port: the notifier decides what to send, this only moves bytes. */
public interface TelegramClient {

    long sendMessage(String chatId, String text, String inlineKeyboardJson);

    void answerCallbackQuery(String callbackQueryId, String text);
}
