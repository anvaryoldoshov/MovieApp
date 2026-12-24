package com.example.movieapp.exception;

public enum ErrorCode {

    // Auth (1000-1099)
    USER_NOT_FOUND(1001, "Foydalanuvchi topilmadi"),
    INVALID_CREDENTIALS(1002, "Email yoki parol noto'g'ri"),
    USER_ALREADY_EXISTS(1003, "Bu email bilan foydalanuvchi allaqachon ro'yxatdan o'tgan"),
    SESSION_NOT_FOUND(1004, "Sessiya topilmadi, qayta kiring"),
    SESSION_EXPIRED(1005, "Sessiya muddati tugagan, qayta kiring"),
    ACCESS_DENIED(1006, "Sizda bu amalni bajarish huquqi yo'q"),
    INVALID_DELETE_CODE(1007, "Tasdiqlash kodi noto'g'ri yoki muddati tugagan"),

    // Series (2000-2099)
    SERIES_NOT_FOUND(2001, "Serial topilmadi"),
    SERIES_HAS_ACTIVE_SUBSCRIBERS(2002, "Bu serialga obunasi faol foydalanuvchilar mavjud, shuning uchun uni o'chirib bo'lmaydi"),

    // Episode (3000-3099)
    EPISODE_NOT_FOUND(3001, "Epizod topilmadi"),
    EPISODE_NOT_BELONG_TO_SERIES(3002, "Bu epizod ushbu serialga tegishli emas"),

    // Banner (4000-4099)
    BANNER_NOT_FOUND(4001, "Banner topilmadi"),

    // Movie Access (5000-5099)
    MOVIE_ACCESS_ALREADY_EXISTS(5001, "Foydalanuvchi bu serialga allaqachon kirish huquqiga ega"),
    MOVIE_ACCESS_NOT_FOUND(5002, "Foydalanuvchida bu serialga kirish huquqi mavjud emas"),
    NO_ACCESS_TO_SERIES(5003, "Siz bu serialni ko'ra olmaysiz. Obuna yoki kirish huquqi mavjud emas"),

    // Payment (6000-6099)
    PAYMENT_INVALID_REQUEST(6001, "To'lov ma'lumotlari noto'g'ri: subscriptionDays yoki seriesId ko'rsatilishi kerak"),
    WALLET_INSUFFICIENT_BALANCE(6002, "Balansda mablag' yetarli emas"),
    WALLET_INVALID_AMOUNT(6003, "Summa noto'g'ri: 1 000 so'mdan 10 000 000 so'mgacha bo'lishi kerak"),
    WALLET_NOTE_REQUIRED(6004, "Balansni o'zgartirish sababini yozing"),

    // File (7000-7099)
    FILE_UPLOAD_FAILED(7001, "Faylni saqlashda xatolik yuz berdi"),

    // Notification (8000-8099)
    NOTIFICATION_NOT_FOUND(8001, "Notifikatsiya topilmadi"),

    // Genre (10000-10099)
    GENRE_NOT_FOUND(10001, "Janr topilmadi"),
    GENRE_ALREADY_EXISTS(10002, "Bu nomdagi janr allaqachon mavjud"),

    // Season (11000-11099)
    SEASON_NOT_FOUND(11001, "Fasl topilmadi"),
    SEASON_HAS_EPISODES(11002, "Bu faslda epizodlar mavjud, avval ularni o'chiring yoki boshqa faslga ko'chiring"),
    SEASON_ALREADY_EXISTS(11003, "Bu raqamli fasl allaqachon mavjud"),

    // Subscription (12000-12099)
    SUBSCRIPTION_PLAN_NOT_FOUND(12001, "Obuna tarifi topilmadi"),
    SUBSCRIPTION_PLAN_IN_USE(12002, "Bu tarifni sotib olganlar bor, uni o'chirib bo'lmaydi. Sotuvni to'xtatish uchun tarifni nofaol qiling"),

    // Comment (13000-13099)
    COMMENT_NOT_FOUND(13001, "Izoh topilmadi"),
    COMMENT_INVALID(13002, "Izoh bo'sh yoki juda uzun (1000 belgigacha)"),
    COMMENT_TOO_FREQUENT(13003, "Juda tez yozyapsiz, birozdan so'ng qayta urinib ko'ring"),

    // Promo code (14000-14099)
    PROMO_NOT_FOUND(14001, "Bunday promokod topilmadi"),
    PROMO_INACTIVE(14002, "Bu promokod hozir faol emas"),
    PROMO_EXPIRED(14003, "Promokod muddati tugagan"),
    PROMO_LIMIT_REACHED(14004, "Promokoddan foydalanish soni tugagan"),
    PROMO_ALREADY_USED(14005, "Siz bu promokoddan allaqachon foydalangansiz"),
    PROMO_ALREADY_EXISTS(14006, "Bu nomdagi promokod allaqachon mavjud"),
    PROMO_INVALID(14007, "Promokod ma'lumotlari noto'g'ri: nom va chegirma qiymatini tekshiring"),
    PROMO_IN_USE(14008, "Bu promokod bilan to'lovlar qilingan, uni o'chirib bo'lmaydi — nofaol qiling"),
    PROMO_NOT_APPLICABLE(14009, "Bu promokod ushbu serial uchun amal qilmaydi"),

    // General (9000-9099)
    INTERNAL_ERROR(9001, "Server xatosi yuz berdi");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }
}
