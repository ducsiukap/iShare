# Database scripts

`seed/` contains manually loaded, fictional business sample data, one file per owning module. `maintenance/` contains reviewed schema/data maintenance operations and is never part of the seed sequence.

Create the current application schema first. Load into an empty development database, in this order: `common.sql`, `user.sql`, `group.sql`, `post.sql`, `interaction.sql`, `statistics.sql`, `administration.sql`. Example from source/backend: `psql -U <user> -d <database> -v ON_ERROR_STOP=1 -f src/main/resources/db/seed/post.sql`.

Files use INSERT/SELECT and generated IDs, do not reset tables or existing accounts, and skip already existing natural keys. They are sample initialization, not a tool for restoring modified accounts. Each file has its own transaction. Do not load alongside older acceptance datasets: another current policy or colliding names can change the intended access lanes. No Spring automatic seed loading is enabled.

Password-enabled sample accounts use `UserDemo!2026`; emails are `<username>@example.com` (fictional, do not send mail). `an_google` and `tuan_setup` have no username yet: use their email local parts. `an_google` is Google-only with a synthetic subject; `binh_11` has both methods. Synthetic subjects cannot log in through real Google. Deleted account `thao_deleted` retains only tombstone identity.

The user seed includes 43 accounts: the original 13 account-state examples plus 30 active regular members, with 10 additional members in each grade (10, 11, 12). Each additional member has a profile, a distinct biography, and consent to sample policy `2026.12`; login emails/passwords are documented next to their inserts in `user.sql`.

User data covers USER/MODERATOR/ADMIN, all verification levels, current/older consent, temporary ban, reactivation window, warning/overdue cycles, deleted identity, profile grade levels, expired sessions/consumed refresh history, used/expired verification/reset links, valid/exhausted OTP and acknowledged avatar cleanup. Dates are relative to initial import. Do not enable lifecycle/email jobs while inspecting warning/overdue samples unless their processing is intended.

Seeded sessions are expired; sign in to create actual JWT-bound sessions. Provider assets/URLs and active credentials are not fabricated. Asset RESERVED/CURRENT/unknown outcomes, valid email-proof possession, concurrent writes and real provider delivery must be created by application operations. These scripts cover stored business shapes, not exhaustive runtime acceptance. Chat/Topic/Notification content is not invented here because it requires those modules' own business seed designs.

For automatic local startup and transactional seed loading, see [Docker runtime](../../../../../../docker/README.md) and the root `compose.yaml`. Maintenance scripts are never loaded by bootstrap.
