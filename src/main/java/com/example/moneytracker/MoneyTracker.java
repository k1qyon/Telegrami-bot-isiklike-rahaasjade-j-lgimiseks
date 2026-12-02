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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class MoneyTracker extends TelegramLongPollingBot {
    private final String botUsername;
    private final String botToken;

    private final Map<Long, Double> userBalances = new HashMap<>();
    private final Map<Long, String> userStates = new HashMap<>();
    private final Map<Long, String> userLanguages = new HashMap<>();
    private final Map<Long, List<String>> userHistory = new HashMap<>();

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
            long chatId = update.getMessage().getChatId();
            String userMessage = update.getMessage().getText();

            if (userMessage.equals("/language") || userMessage.equals("/lang") || userMessage.equals("/start")) {
                sendLanguageSelector(chatId);
                return;
            }

            String state = userStates.get(chatId);
            if ("WAITING_FOR_EXPENSE".equals(state) || "WAITING_FOR_INCOME".equals(state)) {
                String lang = userLanguages.getOrDefault(chatId, "et");
                try {
                    double amount = Double.parseDouble(userMessage.replace(",", "."));
                    double currentBalance = userBalances.getOrDefault(chatId, 0.0);
                    double newBalance;

                    List<String> history = userHistory.computeIfAbsent(chatId, k -> new ArrayList<>());

                    if ("WAITING_FOR_EXPENSE".equals(state)) {
                        newBalance = currentBalance - amount;
                        userBalances.put(chatId, newBalance);

                        String record = "ru".equals(lang) ? "➖ Расход: -" + amount + " €" : "➖ Kulu: -" + amount + " €";
                        history.add(record);

                        if ("ru".equals(lang)) {
                            sendMessage(chatId, "✅ Расход на сумму " + amount + " € успешно добавлен!\nОстаток: " + newBalance + " €");
                        } else {
                            sendMessage(chatId, "✅ Kulu summas " + amount + " € on edukalt lisatud!\nJääk: " + newBalance + " €");
                        }
                    } else {
                        newBalance = currentBalance + amount;
                        userBalances.put(chatId, newBalance);

                        String record = "ru".equals(lang) ? "➕ Пополнение: +" + amount + " €" : "➕ Sissetulek: +" + amount + " €";
                        history.add(record);

                        if ("ru".equals(lang)) {
                            sendMessage(chatId, "✅ Пополнение на сумму " + amount + " € успешно!\nБаланс: " + newBalance + " €");
                        } else {
                            sendMessage(chatId, "✅ Summa " + amount + " € on edukalt lisatud!\nSaldo: " + newBalance + " €");
                        }
                    }

                    userStates.remove(chatId);
                } catch (NumberFormatException e) {
                    if ("ru".equals(lang)) {
                        sendMessage(chatId, "⚠️ Пожалуйста, введи корректное число (например, 15 или 15.50):");
                    } else {
                        sendMessage(chatId, "⚠️ Palun sisesta korrektne number (näiteks 15 või 15.50):");
                    }
                    return;
                }

                sendMenu(chatId);
                return;
            }

            if (!userLanguages.containsKey(chatId)) {
                sendLanguageSelector(chatId);
            } else {
                sendMenu(chatId);
            }

        } else if (update.hasCallbackQuery()) {
            String callData = update.getCallbackQuery().getData();
            long chatId = update.getCallbackQuery().getMessage().getChatId();
            int messageId = update.getCallbackQuery().getMessage().getMessageId();

            String lang = userLanguages.getOrDefault(chatId, "et");

            if (callData.equals("lang_et")) {
                userLanguages.put(chatId, "et");
                updateMenuInMessage(chatId, messageId, "et");
                return;
            } else if (callData.equals("lang_ru")) {
                userLanguages.put(chatId, "ru");
                updateMenuInMessage(chatId, messageId, "ru");
                return;
            }

            if (callData.equals("add_expense")) {
                userStates.put(chatId, "WAITING_FOR_EXPENSE");
                String promptText = "ru".equals(lang) ? "✍️ Введи сумму расхода цифрой:" : "✍️ Sisesta kulu summa numbuna:";

                EditMessageText newText = new EditMessageText();
                newText.setChatId(String.valueOf(chatId));
                newText.setMessageId(messageId);
                newText.setText(promptText);
                try {
                    execute(newText);
                } catch (TelegramApiException e) {
                    e.printStackTrace();
                }
            } else if (callData.equals("add_income")) {
                userStates.put(chatId, "WAITING_FOR_INCOME");
                String promptText = "ru".equals(lang) ? "✍️ Введи сумму пополнения цифрой:" : "✍️ Sisesta sissetuleku summa numbuna:";

                EditMessageText newText = new EditMessageText();
                newText.setChatId(String.valueOf(chatId));
                newText.setMessageId(messageId);
                newText.setText(promptText);
                try {
                    execute(newText);
                } catch (TelegramApiException e) {
                    e.printStackTrace();
                }
            } else if (callData.equals("check_balance")) {
                double currentBalance = userBalances.getOrDefault(chatId, 0.0);
                String balanceText = "ru".equals(lang) ? "💰 Твой текущий баланс: " + currentBalance + " €" : "💰 Sinu praegune saldo: " + currentBalance + " €";

                EditMessageText newText = new EditMessageText();
                newText.setChatId(String.valueOf(chatId));
                newText.setMessageId(messageId);
                newText.setText(balanceText);
                try {
                    execute(newText);
                } catch (TelegramApiException e) {
                    e.printStackTrace();
                }

                sendMenu(chatId);
            } else if (callData.equals("show_history")) {
                List<String> history = userHistory.get(chatId);
                String historyText;

                if (history == null || history.isEmpty()) {
                    historyText = "ru".equals(lang) ? "📜 История операций пуста." : "📜 Ajalugu on tühi.";
                } else {
                    StringBuilder sb = new StringBuilder("ru".equals(lang) ? "📜 История последних операций:\n\n" : "📜 Viimased tehingud:\n\n");
                    int start = Math.max(0, history.size() - 10); // показываем последние 10 операций
                    for (int i = start; i < history.size(); i++) {
                        sb.append(history.get(i)).append("\n");
                    }
                    historyText = sb.toString();
                }

                EditMessageText newText = new EditMessageText();
                newText.setChatId(String.valueOf(chatId));
                newText.setMessageId(messageId);
                newText.setText(historyText);
                try {
                    execute(newText);
                } catch (TelegramApiException e) {
                    e.printStackTrace();
                }

                sendMenu(chatId);
            }
        }
    }

    private void sendLanguageSelector(long chatId) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText("Vali keel / Выберите язык:");

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        List<InlineKeyboardButton> row = new ArrayList<>();

        InlineKeyboardButton btnEt = new InlineKeyboardButton("🇪🇪 Eesti");
        btnEt.setCallbackData("lang_et");
        row.add(btnEt);

        InlineKeyboardButton btnRu = new InlineKeyboardButton("🇷🇺 Русский");
        btnRu.setCallbackData("lang_ru");
        row.add(btnRu);

        rows.add(row);
        markup.setKeyboard(rows);
        message.setReplyMarkup(markup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendMenu(long chatId) {
        String lang = userLanguages.getOrDefault(chatId, "et");
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));

        if ("ru".equals(lang)) {
            message.setText("Выбери действие:");
        } else {
            message.setText("Vali tegevus:");
        }

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        // Первая строка: Расход и Доход
        List<InlineKeyboardButton> row1 = new ArrayList<>();
        InlineKeyboardButton btnExpense = new InlineKeyboardButton("ru".equals(lang) ? "➖ Расход" : "➖ Kulu");
        btnExpense.setCallbackData("add_expense");
        row1.add(btnExpense);

        InlineKeyboardButton btnIncome = new InlineKeyboardButton("ru".equals(lang) ? "➕ Доход" : "➕ Raha");
        btnIncome.setCallbackData("add_income");
        row1.add(btnIncome);

        // Вторая строка: Баланс и История
        List<InlineKeyboardButton> row2 = new ArrayList<>();
        InlineKeyboardButton btnBalance = new InlineKeyboardButton("ru".equals(lang) ? "💰 Баланс" : "💰 Saldo");
        btnBalance.setCallbackData("check_balance");
        row2.add(btnBalance);

        InlineKeyboardButton btnHistory = new InlineKeyboardButton("ru".equals(lang) ? "📜 История" : "📜 Ajalugu");
        btnHistory.setCallbackData("show_history");
        row2.add(btnHistory);

        // Третья строка: Смена языка
        List<InlineKeyboardButton> rowLang = new ArrayList<>();
        InlineKeyboardButton btnLang = new InlineKeyboardButton("ru".equals(lang) ? "🌐 Сменить язык" : "🌐 Muuda keelt");
        btnLang.setCallbackData("lang_et".equals(userLanguages.get(chatId)) ? "lang_ru" : "lang_et");
        rowLang.add(btnLang);

        rows.add(row1);
        rows.add(row2);
        rows.add(rowLang);
        markup.setKeyboard(rows);
        message.setReplyMarkup(markup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void updateMenuInMessage(long chatId, int messageId, String lang) {
        EditMessageText message = new EditMessageText();
        message.setChatId(String.valueOf(chatId));
        message.setMessageId(messageId);
        message.setText("ru".equals(lang) ? "Язык изменен на русский. Выбери действие:" : "Keel on muudetud eesti keeleks. Vali tegevus:");

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        List<InlineKeyboardButton> row1 = new ArrayList<>();
        InlineKeyboardButton btnExpense = new InlineKeyboardButton("ru".equals(lang) ? "➖ Расход" : "➖ Kulu");
        btnExpense.setCallbackData("add_expense");
        row1.add(btnExpense);

        InlineKeyboardButton btnIncome = new InlineKeyboardButton("ru".equals(lang) ? "➕ Доход" : "➕ Raha");
        btnIncome.setCallbackData("add_income");
        row1.add(btnIncome);

        List<InlineKeyboardButton> row2 = new ArrayList<>();
        InlineKeyboardButton btnBalance = new InlineKeyboardButton("ru".equals(lang) ? "💰 Баланс" : "💰 Saldo");
        btnBalance.setCallbackData("check_balance");
        row2.add(btnBalance);

        InlineKeyboardButton btnHistory = new InlineKeyboardButton("ru".equals(lang) ? "📜 История" : "📜 Ajalugu");
        btnHistory.setCallbackData("show_history");
        row2.add(btnHistory);

        List<InlineKeyboardButton> rowLang = new ArrayList<>();
        InlineKeyboardButton btnLang = new InlineKeyboardButton("ru".equals(lang) ? "🌐 Сменить язык" : "🌐 Muuda keelt");
        btnLang.setCallbackData("lang_et".equals(userLanguages.get(chatId)) ? "lang_ru" : "lang_et");
        rowLang.add(btnLang);

        rows.add(row1);
        rows.add(row2);
        rows.add(rowLang);
        markup.setKeyboard(rows);
        message.setReplyMarkup(markup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendMessage(long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText(text);
        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}