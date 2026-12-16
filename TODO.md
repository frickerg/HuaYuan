# TODO: building the app

Instructions for an AI agent. Work through the tasks in order and do one task per change. A task is finished only when its **Done when** checks pass and both test suites are green.

## Conventions

- **Backend packages, by feature:** `io.mugen.huayuan.word`, `.dialogue`, `.audio`, `.review`. Inside each package:
  - `*Controller`: HTTP only.
  - `*Service`: the logic.
  - `*Repository`: Spring Data.
  - DTO records: separate from the entities.
- **API:**
  - Every endpoint lives under `/api`. JSON, camelCase fields.
  - Errors are returned as `ProblemDetail`.
  - Times are `Instant`, stored in UTC.
- **Database:**
  - PostgreSQL, started from `docker-compose.yml` at the repository root.
  - Schema changes only through Flyway migrations in `backend/src/main/resources/db/migration`, named `V<n>__<name>.sql`.
  - Never edit a migration that has been committed.
  - Hibernate `ddl-auto` is `validate`.
- **Frontend:**
  - Standalone components, signals, `inject()`, `@if` and `@for`.
  - One folder per feature in `src/app/<feature>/`.
  - Lazy-load each route with `loadComponent`.
  - HTTP calls only in `*Service` classes.
- **Tests:**
  - Every endpoint has a `@WebMvcTest`.
  - Repositories and migrations are tested with `@DataJpaTest` against Testcontainers PostgreSQL.
  - Every component and service has a Vitest test.
- **API keys: never store them.**
  - Don't write a key into any file: source code, `application.properties`, `.env` files, scripts, the manifest, test fixtures, docs, or commit messages. That applies even to git-ignored files.
  - Code reads a key from an environment variable at runtime, and only by its name (for example `process.env.AZURE_SPEECH_KEY`). The user sets that variable in their own shell.
  - Never print, log or echo a key, and never include it in error messages or reports.
  - If a key is missing, stop with an error naming the variable, and ask the user to set it. Never ask the user to paste the key into the chat.
- **Ask the user before:**
  - adding a dependency not listed in these tasks;
  - choosing a data source;
  - starting task 4 before AUDIO.md records a decision;
  - running anything that costs money;
  - changing anything in this section.

## Fixed decisions

- **Vocabulary:** HSK 3.0, level 1: the **500 words** of the 2021 standard (GF 0025-2021). Characters are simplified only.
- **Word order:** new words are introduced by frequency rank, most frequent first.
- **Scheduler:** SM-2, behind a `Scheduler` interface so FSRS can replace it later.
- **Card types:**
  - for words: `HANZI_TO_MEANING`, `AUDIO_TO_HANZI`, `MEANING_TO_HANZI`;
  - for conversation (task 9): `LINE_LISTEN`, `LINE_RESPOND`, `LINE_PRODUCE`.
- **Audio:** text-to-speech generated once by a script and stored as local files. Audio is never generated during a request. The tool is chosen in [AUDIO.md](AUDIO.md).
- **Grades:** `AGAIN`, `HARD`, `GOOD`, `EASY`.
- **Users:** a single local user for now. No authentication.

## Tasks

Starting point: the tutorial in `TUTORIAL.md` is finished. The following already exist and work:
- a `word` feature: entity, repository, service, controller, `GET/POST/DELETE /api/words`, errors returned as `ProblemDetail`;
- Flyway migrations `V1` (the `word` table) and `V2` (10 seed words), on H2;
- in Angular: list, detail and form pages for words, the dev proxy, and an error interceptor.

Build on this code; don't recreate it.

1. **Move to PostgreSQL**
   - Add `docker-compose.yml` with PostgreSQL.
   - Dependencies:
     - add the `postgresql` driver, `spring-boot-docker-compose` and Testcontainers PostgreSQL;
     - keep H2 only for tests, or drop it once Testcontainers works.
   - Move the H2 datasource URL out of `application.properties`, so that Spring Boot's Docker Compose support provides the connection.
   - The existing migrations must run unchanged on PostgreSQL.
   - *Done when:* `./gradlew bootRun` starts PostgreSQL and the app; `@DataJpaTest` runs against Testcontainers; all tests pass.

2. **HSK 3.0 vocabulary import**
   - New migration (do not edit `V1`/`V2`):
     - add the columns `pinyin_numbered` (`ni3 hao3`), `part_of_speech`, `hsk_level`, `frequency_rank` to `word`;
     - widen `meaning` to `TEXT`.
   - Data file: `backend/src/main/resources/data/hsk3-level1.csv`, with columns `hanzi,pinyin,pinyin_numbered,meaning,part_of_speech,frequency_rank`.
     - Ask the user for the source of the word list and of the frequency ranks. CC-CEDICT can supply the definitions.
     - Record the source and the licence in `data/SOURCES.md`.
   - Write an idempotent importer that runs at startup and upserts on `hanzi`. The 10 seed words get updated, not duplicated.
   - Add the new fields to `Word`, `WordResponse` and the Angular `Word` interface.
   - *Done when:* the table holds 500 rows with `hsk_level = 1`; `frequency_rank` is unique; a test checks the row count and one sample word, 你好.

3. **Vocabulary API and browser: paging and sorting**
   - `GET /api/words?page=&size=&q=` returns a page with `content`, `totalElements`, `page` and `size`, sorted by `frequency_rank`.
   - Frontend: paging controls on `/words`; the detail page shows the new fields.
   - *Done when:* searching for "ni" finds 你; the first page starts with the most frequent word; an unknown id returns a 404 `ProblemDetail`.

4. **Audio: text-to-speech for all HSK 1 words**

   **Prerequisite:** the "Decision" section of [AUDIO.md](AUDIO.md) names the tool, the two voices (female for speaker A and words, male for speaker B) and the licence. Don't start this task without it.

   **Generation script:** `tools/tts/generate.ts`, in TypeScript, run with `npx tsx tools/tts/generate.ts`.
   - **The generator:** a small `Synthesizer` interface (`synthesize(text, voice, options) → audio bytes`) with one implementation for the chosen tool, so another tool can replace it later.
   - **Keys:** read from an environment variable at runtime, never stored (see Conventions).
   - **Input:** the `word` rows, from the CSV file of task 2. Later, the dialogue lines from task 8.
   - **Text sent:**
     - send the characters (`hanzi`), never the pinyin;
     - read single words slightly slower (about 0.9×) so every tone is clear, and sentences at normal speed;
     - use the lively or cheerful style if the tool has one.
   - **Characters with several readings:**
     - Some characters have several readings: 了, 好, 行, 还, 都, 得, 地, 长, 和, 只, 种, 为, 要. A voice can pick the wrong one, especially for a single character with no context.
     - If the tool supports SSML phonemes or pinyin input, force the reading from the word's `pinyin_numbered`.
     - Otherwise, use `tools/tts/overrides.json`, which maps a word to the text actually spoken: a character with the same sound and the intended tone, or a short carrier phrase.
   - **Output format:** mono MP3 or AAC (`.m4a`), whichever the tool produces; both play in every browser.
   - **File names:**
     - each file is named after the SHA-256 of `spoken text + tool + voice + options`;
     - `tools/tts/manifest.json` (committed) maps each `word_id` or `dialogue_line_id` to its file, its duration in milliseconds, the voice and the hash;
     - a second run skips every entry whose hash hasn't changed.
   - **Storage:**
     - the files go to `media/audio/`; add it to the root `.gitignore` unless AUDIO.md says the audio may be published;
     - the backend reads them from the folder set by the `huayuan.audio.dir` property;
     - commit audio files only if AUDIO.md says the licence allows publishing them.
   - **Cost:** for a paid tool, a `--dry-run` first prints the number of characters and the estimated cost. Ask the user before the real run.
   - **Listening review:**
     - the script writes `tools/tts/review.csv`, listing every clip shorter than 250 ms or longer than 3 s for a single word, and every word that contains one of the characters above;
     - the user listens to those clips, wrong readings are fixed, and the script runs again.

   **Backend**
   - Migration: an `audio_clip` table with:
     - `id`, `file_name`, `duration_ms`, `voice`, `content_hash`;
     - either `word_id` or `dialogue_line_id`, never both (a `CHECK` constraint).
   - An importer reads `manifest.json` at startup and upserts the rows on `content_hash`.
   - `GET /api/audio/{id}` streams the file:
     - support range requests, so a range request returns 206;
     - set the right `Content-Type` (`audio/mpeg` or `audio/mp4`) and `Cache-Control: public, max-age=31536000, immutable` (the file name is a content hash, so its content never changes).
   - `WordResponse` gets an `audioId`.

   **Frontend**
   - An `AudioPlayer` component with play, replay and 0.75× speed (through `playbackRate`, without generating a second file).
   - The word detail page uses it.

   *Done when:*
   - all 500 words have a clip;
   - a second run of the script generates nothing;
   - the user has reviewed the flagged clips;
   - a word's detail page plays its audio;
   - a range request returns 206.

5. **Review engine**
   - Migrations:
     - `card` table: `id`, `word_id`, `type`.
     - `review_state` table: `card_id`, `due_at`, `interval_days`, `ease`, `repetitions`, `lapses`.
     - `review_log` table: `card_id`, `grade`, `reviewed_at`, `previous_state` (JSON).
   - Create cards for every word when the importer runs.
   - `Scheduler` interface with an `Sm2Scheduler` implementation, a pure function covered by unit tests for every grade.
   - `GET /api/reviews/due?limit=20` returns due cards first, then new cards in frequency order, at most 10 new cards a day (configurable).
   - `POST /api/reviews/{cardId}` takes `{ "grade": "GOOD" }`, updates the card's `review_state` and appends to `review_log` in a single transaction.
   - The day resets at local midnight; the time zone is a configuration property.
   - *Done when:*
     - the scheduler's unit tests pass;
     - an integration test reviews one card and checks its new `due_at`;
     - new cards follow `frequency_rank`.

6. **Review screen**
   - A `/review` route: prompt → reveal on Space → grade with keys 1 to 4 → next card.
   - Audio plays automatically on `AUDIO_TO_HANZI` cards.
   - Preload the next card's audio.
   - Show pinyin with tone marks and load the Noto Sans SC font.
   - *Done when:* a full session works from the keyboard alone; the session ends with a summary.

7. **Dashboard**
   - Show cards due today, new cards left today, a streak, and a forecast of reviews for the next 7 days, served by `GET /api/stats`.
   - *Done when:* the numbers match what `/review` serves.

8. **Dialogues**
   - Migrations:
     - `dialogue` table: `id`, `title`, `topic`, `hsk_level`, `position` (the order in which dialogues are studied).
     - `dialogue_line` table: `id`, `dialogue_id`, `position`, `speaker` (`A` or `B`), `hanzi`, `pinyin`, `translation`.
     - `dialogue_line_word` table: links each line to the words it uses.
   - **Writing the dialogues:** `backend/src/main/resources/data/dialogues.json`.
     - At least 10 dialogues of 4 to 8 lines, between two speakers.
     - One topic each: greetings, introducing yourself, family, numbers and age, time and dates, food and drink, shopping and prices, asking the way, weather, school and work.
     - Use natural spoken Mandarin, the way people really talk, not textbook sentences.
     - Use only HSK 3.0 level 1 words, plus an allow-list in the same file for people's names and numbers.
     - Each line has hanzi, pinyin with tone marks, and an English translation.
     - The user reviews the text before any audio is generated.
   - **Vocabulary check:**
     - split each line into words with forward maximum matching against the `word` table: at each position, take the longest word that matches;
     - store the result in `dialogue_line_word`;
     - a test fails if any part of a line is neither a known word, an allowed name or number, nor punctuation.
   - **Audio:** run the task 4 script on the dialogue lines, at normal speed, with speaker A on the first voice and speaker B on the second.
   - **Frontend:**
     - a `/dialogues` list;
     - a player that plays the lines one by one, with audio, and toggles for pinyin and translation.
   - *Done when:* at least 10 dialogues are seeded; the vocabulary test passes; every line has audio.

9. **Conversational practice flashcards**
   - Each dialogue line becomes cards that the spaced-repetition engine from task 5 schedules like word cards.
   - **Card types:**

     | Type | Front | Back | Trains |
     |------|-------|------|--------|
     | `LINE_LISTEN` | the line's audio only | hanzi, pinyin, translation | understanding speech |
     | `LINE_RESPOND` | the previous line (audio and hanzi), "How do you reply?" | the actual reply, with audio | conversational reflexes |
     | `LINE_PRODUCE` | the English translation, "Say it in Chinese" | hanzi, pinyin, audio | speaking |

     - `LINE_RESPOND` is only created for lines with `position > 1`; its prompt is the line just before it in the same dialogue.
     - Learners grade themselves with the same four grades. For `LINE_PRODUCE`, they say the line out loud before revealing it.
   - **Schema:** a new migration changes `card`:
     - `word_id` becomes nullable;
     - add `dialogue_line_id`;
     - a `CHECK` constraint ensures exactly one of the two is set.
   - **Creating cards:** the dialogue importer creates the three card types for every line, without duplicates.
   - **Unlocking (comprehensible input):**
     - a line's cards become available as new cards only once **every word in the line** has been introduced as a word card;
     - check this through `dialogue_line_word`;
     - inside a dialogue, keep the line order.
   - **Mixing:**
     - `GET /api/reviews/due` mixes conversation cards with word cards;
     - a separate daily limit applies to new conversation cards (default 5, configurable).
   - **Review screen:**
     - `LINE_LISTEN` plays automatically and hides all text until reveal;
     - `LINE_RESPOND` shows a two-line chat bubble layout;
     - every card can replay its audio, also at 0.75×.
   - *Done when:*
     - each line has its cards, and `LINE_RESPOND` exists only from the second line on;
     - a test shows that a line stays locked until all of its words have been introduced, and unlocks afterwards;
     - a review session mixes both kinds of card;
     - all three card types work from the keyboard alone.

10. **Packaging**
   - A Gradle task builds the frontend and copies `dist/frontend/browser/` into `static/`.
   - A controller forwards any path that is not under `/api` and is not a file to `index.html`.
   - *Done when:* `java -jar` serves both the app and the API on port 8080, and deep links survive a reload.
