# TODO: building the app

Instructions for an AI agent. Work through the tasks in order and do one task per change. A task is finished only when its **Done when** checks pass and both test suites are green.

## Conventions

- **Backend packages, by feature:** `io.mugen.huayuan.word`, `.unit`, `.grammar`, `.dialogue`, `.audio`, `.review`. Inside each package:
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
- **Learning path: units.** The course is a sequence of units. Each unit has three steps:
  1. **Vocabulary:** learn the unit's new words while the older words and grammar come back as reviews.
  2. **Grammar:** learn the unit's grammar points, with example sentences built only from words already learned. For example: 我想做饭 "I want to cook", 我喜欢做饭 "I like to cook", 我会做饭 "I can cook".
  3. **Conversation:** a longer dialogue that uses the unit's words and grammar.
  - The next unit opens as soon as the grammar step is done; the conversation never blocks progress.
  - Afterwards, the words and grammar keep coming back through spaced repetition.
  - The conversation is there to **understand** what was learned. It can be quizzed, but never blocks anything, and its cards never fill the main review queue.
- **Scheduler:** SM-2, behind a `Scheduler` interface so FSRS can replace it later.
- **Card types:**
  - for words: `HANZI_TO_MEANING`, `AUDIO_TO_HANZI`, `MEANING_TO_HANZI`;
  - for grammar (task 8): `GRAMMAR_MEANING`, `GRAMMAR_CLOZE`, `GRAMMAR_PRODUCE`;
  - for conversation (task 10, optional practice only): `LINE_LISTEN`, `LINE_RESPOND`, `LINE_PRODUCE`.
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
   - **Input:** the `word` rows, from the CSV file of task 2. Later, the grammar examples (task 8) and the dialogue lines (task 9).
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
     - `card` table: `id`, `type`, and one source column: `word_id` now, with `grammar_example_id` (task 8) and `dialogue_line_id` (task 10) added later. A `CHECK` constraint ensures exactly one source column is set.
     - `review_state` table: `card_id`, `due_at`, `interval_days`, `ease`, `repetitions`, `lapses`, `introduced_at` (null until the card is first shown).
     - `review_log` table: `card_id`, `grade`, `reviewed_at`, `previous_state` (JSON).
   - Create the three word cards for every word when the importer runs.
   - `Scheduler` interface with an `Sm2Scheduler` implementation, a pure function covered by unit tests for every grade.
   - `GET /api/reviews/due?limit=20` returns due cards first, then new cards. Until task 7, new cards come in frequency order, at most 10 a day (configurable).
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

7. **Units and the learning path**
   - **Data:** `backend/src/main/resources/data/units.json`.
     - About 25 units of about 20 new words each, following `frequency_rank`. Move a word to an earlier unit when a grammar point or the conversation needs it.
     - Each unit lists its words (by hanzi), its grammar point ids (task 8) and its dialogue id (task 9).
     - The agent drafts the file; the user reviews it.
   - **Migrations:**
     - `unit` table: `id`, `position`, `title`;
     - `unit_word` table: `unit_id`, `word_id`;
     - `word.unit_id` is derived from `unit_word`, and every word belongs to exactly one unit.
   - **Progress:** a `learning_progress` table (one row, single user) with `current_unit_id` and `current_step` (`VOCABULARY`, `GRAMMAR` or `DONE`).
     - **Vocabulary step:** new cards come only from the current unit's words, in frequency order, within the daily limit. The step ends when every word card of the unit has been introduced.
     - **Grammar step:** new cards come only from the current unit's grammar cards (task 8), at most 3 new grammar points a day (configurable). The step ends when every grammar card of the unit has been introduced.
     - **Then the next unit opens immediately.** The unit's conversation becomes available at the same moment, as optional practice (tasks 9 and 10). It never blocks anything.
     - "Introduced" means shown at least once, not mastered. Mastery comes from the reviews.
   - **Reviews:** `GET /api/reviews/due` keeps returning due word cards and due grammar cards from all earlier units, before any new card.
   - **API:** `GET /api/path` returns every unit with its state (`LOCKED`, `CURRENT`, `DONE`), the current step, and its progress (introduced / total).
   - **Frontend:** a `/path` page shows the units as a vertical path; the current one is highlighted, and finished units link to their conversation.
   - *Done when:*
     - a test introduces every word card of unit 1 and checks that the step moves to `GRAMMAR`;
     - a test introduces every grammar card and checks that unit 2 opens, with no conversation activity required;
     - due reviews from earlier units still come before new cards.

8. **Grammar**
   - **Data:** `backend/src/main/resources/data/grammar.json`. Each grammar point has:
     - `id`, `unit`, `title` (for example "想 + verb: want to"), `pattern` (`Subject + 想 + Verb (+ Object)`), a short `explanation` in plain English, an optional `contrastGroup` (for example `modal-verbs` for 想, 喜欢, 会, 能, 可以), and the grammar word(s) the pattern is about;
     - 3 to 5 `examples`, each with hanzi, pinyin with tone marks and an English translation.
   - **Writing rules:**
     - examples use only words from the same unit or earlier units, plus names and numbers;
     - check this with a `WordSegmenter` in the `word` package: forward maximum matching against the `word` table, which at each position takes the longest word that matches. Task 9 reuses it;
     - a test fails if any part of an example is neither a word from that unit or an earlier one, an allowed name or number, nor punctuation;
     - start with the most useful HSK 1 patterns: 是, 有, 不 and 没 for negation, questions with 吗, 呢 and question words, 想/喜欢/会/能/可以 + verb, 的, 了, 在 + place, measure words with 个, 太…了;
     - the user reviews the file before any audio is generated.
   - **Migrations:**
     - `grammar_point` table: the fields above, except the examples;
     - `grammar_example` table: `id`, `grammar_point_id`, `position`, `hanzi`, `pinyin`, `translation`, `cloze_word` (the grammar word, which the cloze card hides);
     - add `grammar_example_id` to `card` and extend its `CHECK` constraint.
   - **Card types**, one of each per example:

     | Type | Front | Back |
     |------|-------|------|
     | `GRAMMAR_MEANING` | the Chinese sentence, with audio | the translation, the pattern, the explanation |
     | `GRAMMAR_CLOZE` | the sentence with the grammar word hidden (我___做饭), the translation, and choices from the contrast group (想 / 喜欢 / 会) | the full sentence, with audio |
     | `GRAMMAR_PRODUCE` | the English sentence: "Say it in Chinese" | hanzi, pinyin, audio, the pattern |

     - Cloze: a wrong choice records `AGAIN` automatically; a right choice lets the learner grade `HARD`, `GOOD` or `EASY`.
     - When a grammar point is introduced, show its explanation card (title, pattern, explanation, all examples) once before its first card.
   - **Audio:** run the task 4 script on every example sentence.
   - **Frontend:**
     - the review screen supports the three grammar card types;
     - a `/grammar` page lists the grammar points that have been introduced, with their explanation and examples.
   - *Done when:*
     - every unit has at least one grammar point, and the vocabulary test passes;
     - a cloze card with a wrong choice is logged as `AGAIN`;
     - grammar reviews come back in later units.

9. **Dialogues**
   - Migrations:
     - `dialogue` table: `id`, `unit_id`, `title`, `topic`.
     - `dialogue_line` table: `id`, `dialogue_id`, `position`, `speaker` (`A` or `B`), `hanzi`, `pinyin`, `translation`.
     - `dialogue_line_word` table: links each line to the words it uses.
     - `dialogue_question` table: `id`, `dialogue_id`, `question` (English), `choices` (JSON), `answer_index`.
   - **Writing the dialogues:** `backend/src/main/resources/data/dialogues.json`.
     - **One per unit**, 8 to 14 lines, between two speakers. It's longer than an example sentence and puts the unit's words and grammar into a real situation.
     - Topics follow the units: greetings, introducing yourself, family, numbers and age, time and dates, food and cooking, shopping and prices, asking the way, weather, school and work, hobbies…
     - Use natural spoken Mandarin, the way people really talk, not textbook sentences.
     - Use only words from the unit and earlier units, plus an allow-list in the same file for people's names and numbers.
     - Use each of the unit's grammar points at least once.
     - Each line has hanzi, pinyin with tone marks, and an English translation.
     - Add 3 to 5 multiple-choice comprehension questions per dialogue.
     - The user reviews the text before any audio is generated.
   - **Vocabulary check:**
     - split each line into words with the `WordSegmenter` from task 8;
     - store the result in `dialogue_line_word`;
     - a test fails if any part of a line is neither a word from that unit or an earlier one, an allowed name or number, nor punctuation.
   - **Audio:** run the task 4 script on the dialogue lines, at normal speed, with speaker A on the first voice and speaker B on the second.
   - **Frontend:**
     - a `/dialogues` list, showing only the dialogues of units whose grammar step is done;
     - a player that plays the lines one by one, with audio, and toggles for pinyin and translation; tapping a word shows its meaning;
     - a **comprehension quiz** after the dialogue: the questions, answered immediately, with the score stored but never used to block anything.
   - *Done when:* every unit has a dialogue that passes the vocabulary test and uses all of the unit's grammar points; every line has audio; the quiz works.

10. **Conversation practice (optional)**
    - Dialogue lines become flashcards for extra practice. They live in a **separate, optional practice queue**: they never count toward the main review queue, the daily numbers or unit progress.
    - **Card types:**

      | Type | Front | Back | Trains |
      |------|-------|------|--------|
      | `LINE_LISTEN` | the line's audio only | hanzi, pinyin, translation | understanding speech |
      | `LINE_RESPOND` | the previous line (audio and hanzi), "How do you reply?" | the actual reply, with audio | conversational reflexes |
      | `LINE_PRODUCE` | the English translation, "Say it in Chinese" | hanzi, pinyin, audio | speaking |

      - `LINE_RESPOND` is only created for lines with `position > 1`; its prompt is the line just before it in the same dialogue.
      - Learners grade themselves with the same four grades. For `LINE_PRODUCE`, they say the line out loud before revealing it.
    - **Schema:** a migration adds `dialogue_line_id` to `card` and extends the `CHECK` constraint. A `queue` column (`MAIN` or `PRACTICE`) separates these cards from the rest.
    - **Creating cards:** the dialogue importer creates the three card types for every line, in the `PRACTICE` queue, without duplicates.
    - **Availability:** a dialogue's cards become available once its unit's grammar step is done.
    - **API:** `GET /api/practice/due?dialogueId=` serves the practice queue; `GET /api/reviews/due` never returns these cards.
    - **Frontend:**
      - a "Practise this conversation" button on the dialogue page starts a session;
      - `LINE_LISTEN` plays automatically and hides all text until reveal;
      - `LINE_RESPOND` shows a two-line chat bubble layout;
      - every card can replay its audio, also at 0.75×.
    - *Done when:*
      - each line has its cards, and `LINE_RESPOND` exists only from the second line on;
      - a test shows that practice cards never appear in `GET /api/reviews/due` and never affect `learning_progress`;
      - all three card types work from the keyboard alone.

11. **Dashboard**
    - Show:
      - the current unit and step;
      - cards due today, split into words and grammar;
      - new cards left today;
      - a streak;
      - a forecast of reviews for the next 7 days.
    - Optional conversation practice is shown separately and never counted as "due".
    - Served by `GET /api/stats`.
    - *Done when:* the numbers match what `/review` serves.

12. **Packaging**
   - A Gradle task builds the frontend and copies `dist/frontend/browser/` into `static/`.
   - A controller forwards any path that is not under `/api` and is not a file to `index.html`.
   - *Done when:* `java -jar` serves both the app and the API on port 8080, and deep links survive a reload.
