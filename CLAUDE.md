# Cricket Scorer

Applies to `cricket-scorer-backend` and `cricket-scorer-frontend`. Commands, setup and structure are in each repo's README.

## Product decisions (from the owner)
- Guests score on their device only (IndexedDB) and may import after signing in. Live sharing needs an account.
- Formats: T5, T10, T20, ODI, custom limited overs; free hits, ties, super overs. **No** Test matches or DLS yet.
- Look: "Floodlit stadium": dark-first, night navy, pitch green, amber; light theme as well; designed for phones first. The UI must look polished.
- Frontend and backend must always agree on fields and rules.

## Architecture
- The rules exist twice: TypeScript `src/engine/` and Java `scoring/`. Both run the same `scoring-fixtures/*.json`. **Change a rule in both and add a fixture.**
- The server is the authority for signed-in matches. Scoring calls lock the match row, check owner, scorer lease and version, replay the innings, then return the full `MatchView`.
- The client applies each operation locally first, queues it, and replays in order. A 409 stops the queue and asks the user.
- The live stream only announces a new version; viewers then fetch the snapshot.
- Scorer leases, rate limits and stream subscribers are in memory, so run **one** backend instance.

## Scoring conventions
- `overNumber` starts at 0. `sequenceNumber` starts at 1 and is per innings.
- `extraRuns` is all extras on the ball except penalties, **including** the wide or no-ball run itself. A no-ball with byes is `NO_BALL` plus `secondaryExtraType`.
- Total = `batterRuns + extraRuns + penaltyRuns`.
- Not a legal ball: wide, no-ball, `PENALTY`, and retired or timed-out events.
- Charged to the bowler: bat runs, wides, no-balls; not byes, leg byes or penalties.
- A batter's balls faced include no-balls but not wides.
- A free hit carries over until a legal ball is bowled. On a free hit or no-ball only run out, hit twice and obstruction are possible.
- `RETIRED_HURT` is not a wicket and that batter may return. `RETIRED_OUT` is a wicket.
- Each delivery stores its own striker, non-striker and bowler; these are facts, so correcting earlier runs does not rewrite later balls.
- `lastManStands` (off by default): the last batter carries on alone, always on strike, with a null non-striker. All out is then the whole side, which also drives "won by N wickets" and net run rate. Retired-hurt partners do not stop it and may still return. **The first innings settles it for the whole match** (owner's rule): it can be switched until the second innings starts, never after. On reopens a first innings that ended all out; off ends it while the last batter has not faced a ball. `Innings.lastManStands` is copied from the match.
- "Change batters" (More menu) records `RETIRED_HURT` for each batter who goes off, then `on-field` for the new pair; there is no separate event. Screens say "retired not out", because the player need not be hurt. One undo takes back both.
- The overs, and with them the limit per bowler, can be changed until the second innings starts (owner's rule), never below what was bowled. More overs reopen an innings that had used up its own.
- Super over: one over, two wickets. The side that batted second goes first; repeat while tied.
- Net run rate counts the full quota for a side bowled out, and ignores super overs and no-results.

