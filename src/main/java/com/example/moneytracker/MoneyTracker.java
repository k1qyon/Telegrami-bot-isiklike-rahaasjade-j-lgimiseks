package com.example.moneytracker;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import java.util.ArrayList;
import java.util.List;

@Component
public class MoneyTracker extends TelegramLongPollingBot {
    private final String botUsername;
    private final String botToken;

    public MoneyTracker(
            @Value("${bot.token}") String botToken,
            @Value("${bot.name}") String botUsername) {
        super(botToken);
        this.botToken = botToken;
        this.botUsername = botUsername;
    }

    @Override
    public String getBotUsername() {
        return botUsername;
    }
    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            String chatId = update.getMessage().getChatId().toString();
            String userMessage = update.getMessage().getText();

            System.out.println("Sai sõnumi : " + userMessage);

            SendMessage message = new SendMessage();
            message.setChatId(chatId);
            message.setText("Tere! Ma töötan! Vali tegevus:");

            InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
            List<List<InlineKeyboardButton>> rows = new ArrayList<>();
            List<InlineKeyboardButton> row = new ArrayList<>();

            InlineKeyboardButton btn1 = new InlineKeyboardButton("➕ Lisa kulud");
            btn1.setCallbackData("add_expense");
            row.add(btn1);

            InlineKeyboardButton btn2 = new InlineKeyboardButton("💰 Raha jääk");
            btn2.setCallbackData("check_balance");
            row.add(btn2);

            rows.add(row);
            markup.setKeyboard(rows);
            message.setReplyMarkup(markup);

            try {
                execute(message);
            } catch (TelegramApiException e) {
                e.printStackTrace();
            }
        } else if (update.hasCallbackQuery()) {
            String callData = update.getCallbackQuery().getData();
            long chatId = update.getCallbackQuery().getMessage().getChatId();
            int messageId = update.getCallbackQuery().getMessage().getMessageId();

            String answerText = "";

            if (callData.equals("add_expense")) {
                answerText = "Klõpsasite nupul: Lisa kulu ➕. (Lisamisloogika kuvatakse siin.)";
            } else if (callData.equals("check_balance")) {
                answerText = "Teie praegune saldo: 0 USD 💰";
            }

            EditMessageText newText = new EditMessageText();
            newText.setChatId(String.valueOf(chatId));
            newText.setMessageId(messageId);
            newText.setText(answerText);

            try {
                execute(newText);
            } catch (TelegramApiException e) {
                e.printStackTrace();
            }
        }
    }
}