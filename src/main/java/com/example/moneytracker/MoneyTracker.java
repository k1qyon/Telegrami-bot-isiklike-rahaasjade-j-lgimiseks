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

    // Хранилище данных пользователей
    private final Map<Long, Double> userBalances = new HashMap<>();
    private final Map<Long, String> userStates = new HashMap<>();
    private final Map<Long, String> userLanguages = new HashMap<>(); // chatId -> язык ("et" или "ru")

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
        if (update.hasMessage() && update.hasMessage() && update.getMessage().hasText()) {
            long chatId = update.getMessage().getChatId();
            String userMessage = update.getMessage().getText();

            // Команда смены языка
            if (userMessage.equals("/language") || userMessage.equals("/lang")) {
                sendLanguageSelector(chatId);
                return;
            }

            // Проверяем, ждем ли мы сумму расхода
            if ("WAITING_FOR_AMOUNT".equals(userStates.get(chatId))) {
                String lang = userLanguages.getOrDefault(chatId, "et"); // по умолчанию эстонский
                try {
                    double expense = Double.parseDouble(userMessage.replace(",", "."));
                    double currentBalance = userBalances.getOrDefault(chatId, 0.0);
                    double newBalance = currentBalance - expense;

                    userBalances.put(chatId, newBalance);
                    userStates.remove(chatId);

                    if ("ru".equals(lang)) {
                        sendMessage(chatId, "✅ Расход на сумму " + expense + " € успешно добавлен!\nОстаток: " + newBalance + " €");
                    } else {
                        sendMessage(chatId, "✅ Kulu summas " + expense + " € on edukalt lisatud!\nJääk: " + newBalance + " €");
                    }
                } catch (NumberFormatException e) {
                    if ("ru".equals(lang)) {
                        sendMessage(chatId, "⚠️ Пожалуйста, введи корректное число (например, 15 или 15.50):");
                    } else {
                        sendMessage(chatId, "⚠️ Palun sisesta korrektne number (näiteks 15 või 15.50):");
                    }
                }
                return;
            }

            // Если язык еще не выбран — предлагаем выбрать, иначе показываем меню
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
            String answerText = "";

            // Обработка выбора языка
            if (callData.equals("lang_et")) {
                userLanguages.put(chatId, "et");
                answerText = "Keel on muudetud eesti keeleks. Vali tegevus:";
                updateMenuInMessage(chatId, messageId, answerText, "et");
                return;
            } else if (callData.equals("lang_ru")) {
                userLanguages.put(chatId, "ru");
                answerText = "Язык изменен на русский. Выбери действие:";
                updateMenuInMessage(chatId, messageId, answerText, "ru");
                return;
            }

            // Обработка кнопок меню
            if (callData.equals("add_expense")) {
                userStates.put(chatId, "WAITING_FOR_AMOUNT");
                answerText = "ru".equals(lang) ? "✍️ Введи сумму расхода цифрой:" : "✍️ Sisesta kulu summa numbuna:";
            } else if (callData.equals("check_balance")) {
                double currentBalance = userBalances.getOrDefault(chatId, 0.0);
                answerText = "ru".equals(lang) ? "💰 Твой текущий баланс: " + currentBalance + " €" : "💰 Sinu praegune saldo: " + currentBalance + " €";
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

    // Меню выбора языка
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

    // Главное меню с учетом выбранного языка
    private void sendMenu(long chatId) {
        String lang = userLanguages.getOrDefault(chatId, "et");
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));

        if ("ru".equals(lang)) {
            message.setText("Привет! Я работаю! Выбери действие:");
        } else {
            message.setText("Tere! Ma töötan! Vali tegevus:");
        }

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        List<InlineKeyboardButton> row = new ArrayList<>();

        InlineKeyboardButton btn1 = new InlineKeyboardButton("ru".equals(lang) ? "➕ Добавить расход" : "➕ Lisa kulud");
        btn1.setCallbackData("add_expense");
        row.add(btn1);

        InlineKeyboardButton btn2 = new InlineKeyboardButton("ru".equals(lang) ? "💰 Баланс" : "💰 Raha jääk");
        btn2.setCallbackData("check_balance");
        row.add(btn2);

        // Кнопка смены языка в меню
        List<InlineKeyboardButton> rowLang = new ArrayList<>();
        InlineKeyboardButton btnLang = new InlineKeyboardButton("ru".equals(lang) ? "🌐 Сменить язык" : "🌐 Muuda keelt");
        btnLang.setCallbackData("lang_et".equals(userLanguages.get(chatId)) ? "lang_ru" : "lang_et"); // переключатель
        rowLang.add(btnLang);

        rows.add(row);
        rows.add(rowLang);
        markup.setKeyboard(rows);
        message.setReplyMarkup(markup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    // Обновление сообщения при смене языка через кнопку
    private void updateMenuInMessage(long chatId, int messageId, String text, String lang) {
        EditMessageText message = new EditMessageText();
        message.setChatId(String.valueOf(chatId));
        message.setMessageId(messageId);
        message.setText(text.contains("Keel") ? "Keel on muudetud eesti keeleks. Vali tegevus:" : "Язык изменен на русский. Выбери действие:");

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        List<InlineKeyboardButton> row = new ArrayList<>();

        InlineKeyboardButton btn1 = new InlineKeyboardButton("ru".equals(lang) ? "➕ Добавить расход" : "➕ Lisa kulud");
        btn1.setCallbackData("add_expense");
        row.add(btn1);

        InlineKeyboardButton btn2 = new InlineKeyboardButton("ru".equals(lang) ? "💰 Баланс" : "💰 Raha jääk");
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