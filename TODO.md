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
- **Ask the user before:**
  - adding a dependency not listed in these tasks;
  - choosing a data or audio source;
  - changing anything in this section.

## Fixed decisions

- **Vocabulary:** HSK 3.0, level 1: the **500 words** of the 2021 standard (GF 0025-2021). Characters are simplified only.
- **Word order:** new words are introduced by frequency rank, most frequent first.
- **Scheduler:** SM-2, behind a `Scheduler` interface so FSRS can replace it later.
- **Card types:** `HANZI_TO_MEANING`, `AUDIO_TO_HANZI`, `MEANING_TO_HANZI`.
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

4. **Audio**
   - Migration: an `audio_clip` table with `id`, `word_id` or `dialogue_line_id`, `file_path`, `duration_ms`, `source`, `licence`.
   - Ask the user which audio source to use: native recordings or text-to-speech. Generated audio must be created once by a script in `tools/`, never on a request.
   - `GET /api/audio/{id}` streams the file with HTTP range requests and `Cache-Control` headers.
   - Frontend: an `AudioPlayer` component with play, replay and 0.75× speed.
   - *Done when:* a word's detail page plays its audio; a range request returns 206.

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
     - `dialogue` table: `id`, `title`, `topic`, `hsk_level`.
     - `dialogue_line` table: `id`, `dialogue_id`, `position`, `speaker`, `hanzi`, `pinyin`, `translation`.
     - `dialogue_line_word` table, linking each line to the words it uses.
   - Data: dialogues written from HSK 3.0 level 1 words only. A test fails if a line uses a word that is not in the `word` table.
   - Frontend: a `/dialogues` list and a player that plays the lines one by one, with audio, and toggles for pinyin and translation.
   - *Done when:* at least 5 dialogues are seeded; the vocabulary test passes.

9. **Packaging**
   - A Gradle task builds the frontend and copies `dist/frontend/browser/` into `static/`.
   - A controller forwards any path that is not under `/api` and is not a file to `index.html`.
   - *Done when:* `java -jar` serves both the app and the API on port 8080, and deep links survive a reload.
