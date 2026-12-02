# Table `account` (tbcrealmd)

Shared by auth and world. Primary key `id`. Unique `username` (store uppercase).

| Column | Role |
|--------|------|
| `id` | Account id on the wire after auth (session.accountId) |
| `username` | SRP identity |
| `gmlevel` | 0–3 |
| `sessionkey` | Hex `K` (40 bytes) written by auth, read by world |
| `v`, `s` | SRP verifier and salt (hex) |
| `locked`, `lockedIp` | If locked=1, IP must match |
| `failed_logins` | Auth increments; may ban |
| `expansion` | 0 or 1 |
| `mutetime` | Unix time mute expiry |
| `locale`, `os`, `platform` | Last logon client info |
| `token` | TOTP secret (optional) |
| `flags` | AccountFlags |

## Related

- `account_banned` — `account_id`, `active`, `banned_at`, `expires_at` (`expires_at = banned_at` means permanent)
- `ip_banned` — keyed by IP
- `account_logons` — audit
- `realmcharacters` — `(realmid, acctid) → numchars` for realm list

## Invariants

- Never store plaintext password.
- World process must see the same `sessionkey` the client used for `CMSG_AUTH_SESSION`.
- Sample rows in `realmd.sql` (ADMINISTRATOR, PLAYER, …) use known verifiers; change them in production.

Source: `sql/base/realmd.sql`.
