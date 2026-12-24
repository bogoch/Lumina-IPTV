# lumina-clock

A small Cloudflare Worker that reads the match clock in one picture of a football broadcast, for
"מה פספסתי?" in leagues whose data has match minutes but no real times.

`POST /clock`, body: one JPEG (up to 400 KB), header `Authorization: Bearer <Firebase ID token>`.
Answers `{"visible":true,"minutes":67,"seconds":12,"addedMinutes":0,"addedSeconds":0}`, or
`{"visible":false}`. The added time is the small clock that runs while the main one stands at 45:00 or 90:00.

- Only the signed-in owner may call it: the token's signature, project, expiry and verified email are
  checked, and the email must equal the secret `ALLOWED_EMAIL`. Without that secret it refuses everyone.
- It can't be used as a general Claude endpoint: the question is fixed here, the caller sends a picture.
- The Claude key and the caps (5$ a day per app, 100$ a month) are in the `claude-gateway` Worker.

Test: `npm test`. Deploy: `npx wrangler deploy`, then `npx wrangler secret put ALLOWED_EMAIL`.
