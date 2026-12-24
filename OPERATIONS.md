# תפעול

לעתיד, ל־`/portfolio` ול־night-shift. אף פעם לא כותבים כאן ערך של סוד, רק איפה הוא שמור.

## איך מריצים
- בדיקות: `./gradlew :app:testDebugUnitTest` (רצות ב־CI בכל PR).
- קומפילציה מקומית בענן (אם יש SDK ב־`~/android-sdk`): `./gradlew :app:compileDebugKotlin`, עם `app/google-services.json` מדומה שלא נכנס לריפו.
- צילומי מסך: workflow בשם Screenshots רץ בכל PR (Robolectric + Roborazzi), התמונות בלוג העבודה.

## איך משחררים
- כל push ל־`main` בונה APK מסוג `optimized`, מריץ אותו באמולטור, ומפרסם GitHub Release (`versionCode = 100 + run number`).
- כל Release כולל `LuminaTV.apk` בשם קבוע ו־`mapping-bN.txt` לפענוח קריסות.
- האפליקציה בודקת עדכונים בכל פתיחה ומציעה להתקין.
- חזרה לגרסה קודמת: revert ב־PR, וה־Release הבא מחליף.

## כלי הבנייה (GitHub Actions)
- כל כלי חיצוני נעול ל־SHA מלא, והגרסה כתובה בהערה לידו. לא מחזירים לתגית כמו `@v4`.
- פעם בחודש משימה מתוזמנת בודקת גרסאות חדשות והתראות אבטחה, ופותחת PR אם צריך. Dependabot לא מתריע על כלים שנעולים ל־SHA.
- מעדכנים רק לגרסה שיצאה לפני שבועיים לפחות, חוץ מתיקון אבטחה, ואחרי שקוראים מה השתנה בה.

## שרת קריאת השעון
- בדיקות: `npm test` בתוך `server/lumina-clock` (רצות גם ב־CI). העלאה: `npx wrangler deploy` מאותה תיקייה, במחשב שמחובר ל־Cloudflare.
- כיבוי: מוחקים את ה־Worker `lumina-clock`. האפליקציה חוזרת לזמנים משוערים.

## שירותים וחשבונות
| שירות | למה | חשבון / פרויקט | עלות חודשית | הערות |
|---|---|---|---|---|
| GitHub Actions | CI, Release, צילומי מסך | bogoch/Lumina-IPTV | 0 | ריפו ציבורי |
| Firebase Auth + Firestore | התחברות Google וסנכרון | gen-lang-client-0837912675, מסד בשם מ־`firebase.json` | 0 | נוצר ב־AI Studio; אין ליונתן הרשאת בעלים, חוקים לא ניתנים לשינוי |
| Firebase Crashlytics | קריסות | אותו פרויקט | 0 | הקונסול לא נגיש; יש דוח תקלות בתוך האפליקציה |
| Highlightly | נתוני כדורגל לליגת העל, לליגה הלאומית ולגביעים | המפתח של יונתן | 0 | 100 בקשות ביום |
| Cloudflare Worker `lumina-clock` | קורא את שעון המשחק מתמונה, בשביל "מה פספסתי?" בליגה הישראלית | החשבון של יונתן; הקוד ב־`server/lumina-clock` | מהקרדיטים של Claude, הערכה: פחות מסנט למשחק | קורא ל־Worker `claude-gateway`, ששומר את המפתח ואת התקרות (5$ ביום לאפליקציה, 100$ בחודש) |
| ESPN, TheSportsDB | לוחות משחקים ותוצאות | בלי חשבון | 0 | ESPN לא רשמי |
| ספק IPTV | ערוצים ותוכן | של יונתן | של יונתן | פרטים רק באפליקציה |

## סודות
| שם | איפה שמור | משמש ל | תוקף / סיבוב |
|---|---|---|---|
| `DEBUG_KEYSTORE_BASE64` | GitHub secrets | חתימת ה־APK | לא פג; מפתח חדש שובר עדכון במקום. יש גיבוי מחוץ לריפו אצל יונתן (אישר 2026-12-20) |
| `GOOGLE_SERVICES_JSON` | GitHub secrets | `app/google-services.json` ב־CI | |
| `HIGHLIGHTLY_KEY`, `API_FOOTBALL_KEY` | GitHub secrets | בדיקות חד־פעמיות ב־Actions בלבד | |
| `ALLOWED_EMAIL` | סוד של ה־Worker `lumina-clock` | החשבון היחיד שיכול להשתמש בו | מחליפים אם מתחברים לאפליקציה עם חשבון אחר |
| מפתח Highlightly לשימוש | בהגדרות האפליקציה, מסונכרן לחשבון | מרכז הכדורגל | |

## כתובות
- הורדה קבועה: https://github.com/bogoch/Lumina-IPTV/releases/latest/download/LuminaTV.apk (קוד Downloader: 4892553)
- Releases: https://github.com/bogoch/Lumina-IPTV/releases

## כיבוי (אם מקפיאים)
1. לכבות את המשימה המתוזמנת החודשית של כלי הבנייה (אין workflows מתוזמנים).
2. להעביר את הריפו לארכיון; האפליקציה המותקנת ממשיכה לעבוד, רק בלי עדכונים.
