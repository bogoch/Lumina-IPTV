# Lumina TV

נגן IPTV אישי לטלוויזיה ולטלפון, בעברית, עם ערוצים חיים, מדריך שידורים, סרטים וסדרות ומרכז כדורגל.

```yaml
audience: personal        # personal | family | public | commercial
platform: android         # Kotlin + Compose, phone + tablet + Android TV
size: L                   # S | M | L
merge_mode: approval      # one PR per bundled update; merge after green CI + the owner's tap (safety net always applies)
stage: build              # in daily use, features added in bundled updates
review_date: 2027-01-20   # check it's still the app in use
usage_counter: false
repo: public              # public only so the in-app updater can read Releases without a login
backup: false             # settings, favourites and history already sync to the Google account (Firestore)
mcp_tools: false
```

## משתמשים ומכשירים
יונתן בלבד. בעיקר טלוויזיה (Mi TV Stick, אנדרואיד 11, זיכרון חלש, כ־14 אלף ערוצים) וגם טלפון. כל יום.

## משימות מרכזיות
1. לפתוח ערוץ חי ולדפדף בין ערוצים מהשלט, מהר ובלי תקיעות.
2. לראות מה משודר עכשיו ומה הבא (מדריך שידורים), ולקבוע תזכורת.
3. לעקוב אחרי משחקי כדורגל: מתי, באיזה ערוץ, תוצאה, הרכבים וסטטיסטיקה, וכפתור "צפה".
4. סרטים וסדרות מהספק, עם "המשך צפייה".
5. טלפון וטלוויזיה ביחד: שליחה לטלוויזיה, תזכורות משותפות, סנכרון דרך החשבון.

## נתונים
- ערוצים, סרטים וסדרות: ספק ה־IPTV של המשתמש (Xtream או M3U), עם הסיסמה שלו.
- מדריך שידורים: XMLTV מהספק או מקור ציבורי.
- כדורגל: ESPN (API לא רשמי), TheSportsDB (מפתח חינמי), Highlightly (מפתח חינמי של המשתמש, 100 בקשות ביום, מוזן באפליקציה ולא בריפו).
- סנכרון: Firestore בפרויקט Firebase שנוצר ב־AI Studio. החוקים לא ניתנים לשינוי (אין הרשאת בעלים), אז מידע חדש מתאים את עצמו לחוקים הקיימים.

## מחוץ לתחום
- נעילת PIN או בקרת הורים.
- הגברת שמע לילית.
- התראות גול לליגת העל (אין מקור חינמי וחוקי בזמן אמת).
- כל דבר בתשלום בלי אישור מראש.

## ההנחה המסוכנת
מכשיר טלוויזיה חלש עם קטלוג ענק: תקיעות וקריסות זיכרון. · נבדק בשימוש אמיתי, טופל (PR 24, 28, 31) ונשאר כלל: אף פעם לא לולאה על כל הערוצים ב־Main.

## הצלחה
יונתן פותח את האפליקציה בטלוויזיה כל יום במקום אפליקציית IPTV אחרת, ומתקין עדכונים דרך העדכון שבתוך האפליקציה.

## תוכנית
- [x] נגן, מדריך, סרטים וסדרות, סנכרון לחשבון
- [x] עדכון מתוך האפליקציה, CI עם בדיקות ובדיקת הפעלה באמולטור
- [x] מרכז כדורגל והתראות
- [x] 30 הרעיונות מ־2026-12-19, בארבעה עדכונים (PR 32 עד 35) וליטוש עיצוב (PR 36)
- [ ] הבא: לפי מה שיונתן מבקש, או `/ideas` / `/night-shift`
