# TODO: building the app

Instructions for an AI agent. Work through the tasks in order and do one task per change. A task is finished only when its **Done when** checks pass and both test suites are green.

## Conventions

- **Backend packages, by feature:** `io.mugen.huayuan.word`, `.unit`, `.tone`, `.grammar`, `.dialogue`, `.audio`, `.review`. Inside each package:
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
- **Word order:** new words are introduced by frequency rank, most frequent first. A word may move to an earlier unit when that unit's grammar or conversation needs it.
- **Learning path: units.** The course starts with **unit 0 (sounds and tones)**, followed by about 25 units of about 20 words each. Every unit follows the same flow:
  1. **Introduction:** a short text explaining what the unit teaches and why it's useful, a note on Chinese culture tied to the unit's topic, and a pronunciation tip.
  2. **Vocabulary:** learn the unit's new words while older words and grammar come back as reviews.
  3. **Grammar:** learn the unit's grammar points, with example sentences built only from words already learned. For example: 我想做饭 "I want to cook", 我喜欢做饭 "I like to cook", 我会做饭 "I can cook".
  4. **Conversation test:** a longer dialogue that uses the unit's words and grammar, with a comprehension test and optional practice cards.
  - **A unit is complete when its grammar step is done.** The study sessions then move on to the next unit, if it is open.
  - Words and grammar keep coming back through spaced repetition. Conversation cards never enter the main review queue.
  - **Locks:** a unit opens only when the previous unit's **conversation test is passed** (`huayuan.quiz-pass-percent`, 75 %: 3 of 4 questions). Unit 0 has no conversation, so completing it opens unit 1. A locked unit can't be opened at all: its page, conversation, test and practice cards return `403`.
  - **Waiting for the test:** when a unit is complete but its test isn't passed, the current step becomes `QUIZ`. Reviews continue, no new cards come, and the session and dashboard link to the test. Passing it moves the path on. The test can be taken as soon as a unit is open, even before its cards are done, and retaken any number of times.
  - **Library:** completed units are also listed in the library.
- **Scheduler:** SM-2, behind a `Scheduler` interface. FSRS replaces it later (task 13).
- **Card types:**
  - for tones (unit 0): `TONE_LISTEN`;
  - for words: `HANZI_TO_MEANING`, `AUDIO_TO_HANZI` (recognition), and `MEANING_TO_HANZI` (production: say the word out loud and picture its characters; there's no handwriting). A word's production card is introduced only after both recognition cards have each reached an interval of at least 4 days;
  - for grammar: `GRAMMAR_MEANING`, `GRAMMAR_CLOZE`, `GRAMMAR_PRODUCE`. The production card follows the same 4-day rule;
  - for conversation (optional practice only): `LINE_LISTEN`, `LINE_RESPOND`, `LINE_PRODUCE`.
- **Daily limits** count new **items** (words, grammar points), not cards: 8 new words a day and 2 new grammar points a day by default, both configurable. Two cards of the same item are never both new on the same day.
- **Audio:** text-to-speech generated once by a script and stored as local files, **one clip per item**: every word, tone item, grammar example and dialogue line. Audio is never generated during a request. The tool is chosen in [AUDIO.md](AUDIO.md).
- **Tones and pinyin:**
  - word pinyin uses dictionary tones (不 = bù);
  - sentence pinyin shows the tone change of 不 and 一 (不是 → bú shì) but not the third-tone change (你好 stays nǐ hǎo), as most textbooks do;
  - tone cards are graded against the tones actually heard (`spokenTones`, so 你好 = 2-3), and the reveal explains any change.
- **Grades:** `AGAIN`, `HARD`, `GOOD`, `EASY`. Cards that can be checked automatically (`TONE_LISTEN`, `GRAMMAR_CLOZE`) record `AGAIN` on a wrong answer.
- **Content quality:** all Chinese text (words, examples, dialogues, introductions) is reviewed by the user before audio is generated. Review by a native speaker is strongly recommended before relying on it, because generated Chinese can sound unnatural or be subtly wrong.
- **Users:** a single local user for now. No authentication.

## Learning design: what the research supports

This section explains the design, so that later changes don't break it by accident.

| Design choice | Evidence | Status |
|---------------|----------|--------|
| Reviews spread over time (spaced repetition) | Spacing is one of the most robust findings in memory research (Cepeda et al., 2006, meta-analysis of distributed practice). | Kept |
| Flashcards that ask, instead of showing | Retrieving an answer strengthens memory more than rereading it: the testing effect (Roediger & Karpicke, 2006). | Kept |
| Reviews from all earlier units mixed together | Mixing material (interleaving) improves long-term retention and helps tell similar items apart (Kornell & Bjork, 2008). | Kept |
| Explicit grammar explanations with examples | Explicit instruction produces larger gains than exposure alone (Norris & Ortega, 2000; Spada & Tomita, 2010). | Kept |
| Fill-in-the-blank cards contrasting similar words (想 / 喜欢 / 会) | Same interleaving effect: practising similar items side by side sharpens the difference. | Kept |
| Conversations made of known words | Comprehension needs about 95–98 % of the words to be known (Hu & Nation, 2000). | Kept |
| Passing the conversation test opens the next unit | Understanding a whole conversation, by ear, is the real goal of a unit, so it is the gate. The test is short (4 questions, 3 to pass), open as soon as the unit is, and can be retaken at once. | Changed: conversations used to never block progress |
| Unit 0 on tones, with audio in two voices | Training with varied speakers improves tone perception for learners whose language isn't tonal (Wang et al., 1999). Explicit pronunciation teaching works (Lee, Jang & Plonsky, 2015). | **Added** |
| Recognition before production | Learners recognise a word before they can produce it, and production is harder (Nation, *Learning Vocabulary in Another Language*). Starting all three cards of a word on day one overloads new learners. | **Changed** |
| Daily limits per item, not per card | Three cards per word made "10 new cards a day" mean about 3 words a day, and the review load hard to predict. | **Changed** |
| Pinyin hidden until the reveal on character cards | Pinyin that's always visible lets learners read it and ignore the characters. | **Changed** |
| An example sentence on the back of word cards | Words are remembered and used better when met in context, not only as isolated pairs. | **Added** |
| "Say it out loud" prompts on production cards | Saying words aloud improves memory compared with silent reading: the production effect (MacLeod et al., 2010). | **Added** |
| Unit introductions with culture notes | Motivation predicts persistence, and a short preview of what's coming helps organise new material. The evidence is weaker here, but the cost is low. | **Added** |
| Suggesting to re-listen to older conversations | Spacing applies to listening too: hearing a known dialogue again after some time strengthens what it contains. | **Added** (optional) |
| Self-grading | Learners tend to grade themselves generously. Automatic checks are used where possible (tones, fill in the blank). | Partly addressed |
| SM-2 | It works, but it's from 1987. FSRS, fitted on large review datasets, generally reaches the same retention with fewer reviews. | FSRS planned (task 13) |

## Tasks

Starting point: the tutorial in `TUTORIAL.md` is finished. The following already exist and work:
- a `word` feature: entity, repository, service, controller, `GET/POST/DELETE /api/words`, errors returned as `ProblemDetail`;
- Flyway migrations `V1` (the `word` table) and `V2` (10 seed words), on H2;
- in Angular: list, detail and form pages for words, the dev proxy, and an error interceptor;
- DevExtreme: the word list is a `dx-data-grid` fed by a `CustomStore`, and the form uses `dx-text-box` editors;
- Playwright: `e2e/` with a mocked-API test of deleting a word (`npm run e2e`).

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

   **Prerequisite:** the "Decision" section of [AUDIO.md](AUDIO.md) names the tool, the two voices (female for speaker A, words and grammar examples; male for speaker B) and the licence. Don't start this task without it.

   **Generation script:** `tools/tts/generate.ts`, in TypeScript, run with `npx tsx tools/tts/generate.ts`.
   - **The generator:** a small `Synthesizer` interface (`synthesize(text, voice, options) → audio bytes`) with one implementation for the chosen tool, so another tool can replace it later.
   - **Keys:** read from an environment variable at runtime, never stored (see Conventions).
   - **Input:** the `word` rows, from the CSV file of task 2. Later, the tone items (task 8, in both voices), the grammar examples (task 9) and the dialogue lines (task 10).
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
     - `tools/tts/manifest.json` (committed) maps each item (word, tone item, grammar example or dialogue line) to its file, its duration in milliseconds, the voice and the hash;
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
     - one source column, `word_id` for now; tasks 8, 9 and 10 add `tone_item_id`, `grammar_example_id` and `dialogue_line_id`. A `CHECK` constraint ensures exactly one is set.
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
     - `card` table: `id`, `type`, `queue` (`MAIN` or `PRACTICE`), and one source column: `word_id` now; `tone_item_id` (task 8), `grammar_example_id` (task 9) and `dialogue_line_id` (task 11) are added later. A `CHECK` constraint ensures exactly one source column is set.
     - `review_state` table: `card_id`, `due_at`, `interval_days`, `ease`, `repetitions`, `lapses`, `introduced_at` (null until the card is first shown).
     - `review_log` table: `card_id`, `grade`, `reviewed_at`, `previous_state` (JSON).
   - Create the three word cards for every word when the importer runs.
   - Production cards (`MEANING_TO_HANZI`, later `GRAMMAR_PRODUCE`) stay unavailable until the recognition cards of the same item have an interval of at least 4 days.
   - `Scheduler` interface with an `Sm2Scheduler` implementation, a pure function covered by unit tests for every grade.
   - `GET /api/reviews/due?limit=20` returns due cards first, then new cards:
     - only cards in the `MAIN` queue;
     - new items within the daily limits (8 words, 2 grammar points);
     - never two new cards of the same item on the same day;
     - until task 7, new words come in frequency order.
   - `POST /api/reviews/{cardId}` takes `{ "grade": "GOOD" }`, updates the card's `review_state` and appends to `review_log` in a single transaction.
   - The day resets at local midnight; the time zone is a configuration property.
   - *Done when:*
     - the scheduler's unit tests pass;
     - an integration test reviews one card and checks its new `due_at`;
     - a test checks that `MEANING_TO_HANZI` appears only after the 4-day threshold;
     - new words follow `frequency_rank`.

6. **Review screen**
   - A `/review` route: prompt → reveal on Space → grade with keys 1 to 4 → next card.
   - **Character cards:** pinyin stays hidden until the reveal.
   - **Audio:** audio cards play automatically, and any card can replay its audio, also at 0.75×. Preload the next card's audio.
   - **Production cards:** a "Say it out loud" prompt before the reveal.
   - **Back of a word card:** pinyin with tone marks, the meaning, and one example sentence that uses the word (from grammar examples or dialogues once they exist), with audio.
   - Load the Noto Sans SC font.
   - *Done when:* a full session works from the keyboard alone; the session ends with a summary.

7. **Units, introductions and the library**
   - **Data:** `backend/src/main/resources/data/units.json`.
     - Unit 0 (sounds and tones, task 8), then about 25 units of about 20 words each, following `frequency_rank`.
     - Each unit has `position`, `title`, its words (by hanzi), its grammar point ids (task 9), its dialogue id (task 10) and an **introduction** in English, with Chinese examples:
       - **What and why** (about 100 words): what the learner will be able to say after this unit, and in which real situations.
       - **Culture note** (about 150 words), tied to the unit's topic. Examples: how to address people (老师, 先生, 小姐), why people ask 你吃了吗, tea culture, lucky and unlucky numbers (8 and 4), red envelopes, family and the many words for relatives, haggling at markets, how dates and ages are counted.
       - **Pronunciation tip** (about 80 words): a tone pair, the tone change of 不 and 一, two third tones in a row, the neutral tone, retroflex sounds.
       - Written warmly and concretely, never like a textbook preface. `samples/units-0-1.json` shows the intended length and style of the introductions and of the word, grammar and tone items (ignore its hosts and walkthrough, which are not part of this plan).
     - The agent drafts the file; the user reviews it.
   - **Migrations:**
     - `unit` table: `id`, `position`, `title`, `intro_what`, `intro_culture`, `intro_pronunciation`;
     - `unit_word` table: `unit_id`, `word_id`. Every word belongs to exactly one unit;
     - a `learning_progress` table (one row, single user) with `current_unit_id` and `current_step` (`VOCABULARY` or `GRAMMAR`);
     - a `unit_completion` table: `unit_id`, `completed_at`.
   - **Progress:**
     - **When a unit opens:** show its introduction once before its first new card. It can be skipped.
     - **Vocabulary step:** new cards come only from the current unit's words, within the daily limit. The step ends when every recognition card of the unit has been introduced.
     - **Grammar step:** new cards come only from the current unit's grammar cards. The step ends when every grammar card of the unit has been introduced.
     - **Then the unit is complete:** record `completed_at`. If the unit's test is passed, the study sessions move on to the next unit; otherwise the step becomes `QUIZ` until it is.
     - "Introduced" means shown at least once, not mastered. Mastery comes from the reviews.
   - **Reviews:** `GET /api/reviews/due` keeps returning due cards from every earlier unit, before any new card.
   - **API:**
     - `GET /api/path` returns every unit with its state (`LOCKED`, `OPEN`, `CURRENT` or `COMPLETE`), whether its test is passed, the current step and its progress (introduced / total);
     - `GET /api/units/{id}` returns the introduction, the words, the grammar points and the dialogue id, or `403` with the reason when the unit is locked.
   - **Frontend:**
     - a `/path` page shows the units as a vertical path, with the current one highlighted;
     - the `/path` page links every open unit; a locked unit shows a lock and says which test opens it;
     - a `/units/:id` page shows the introduction, the unit's words and grammar points, and a link to its conversation;
     - a **library** (`/library`) lists every complete unit, with its last listen and quiz score.
   - *Done when:*
     - a test introduces every recognition card of unit 1 and checks that the step moves to `GRAMMAR`;
     - a test introduces every grammar card of unit 1, checks that unit 2 stays locked and the step is `QUIZ`, fails the test (still locked), passes it, and checks that unit 2 is current;
     - a test passes unit 1's test early and checks that unit 2 follows as soon as unit 1's cards are done;
     - due reviews from earlier units come before new cards;
     - a complete unit appears in the library and stays there;
     - a test checks that a locked unit's page, conversation, test and practice cards all return `403`.

8. **Unit 0: sounds and tones**
    - **Switch:** `huayuan.tone-unit` (default `false`). Text-to-speech can't say isolated syllables and tone pairs clearly enough, so the unit stays off until native recordings exist. Off: the path starts at unit 1, which is open; a learner on unit 0 moves to unit 1 at startup; tone cards are never served and left out of the counts; `/api/units/0` returns `404`.
   - **Content** (`backend/src/main/resources/data/tones.json`):
     - the four tones and the neutral tone, with a single-syllable series such as 妈/麻/马/骂/吗;
     - the 20 tone pairs (first syllable tone 1–4 × second syllable tone 1–4 and neutral), each illustrated with a real HSK 1 word;
     - tone-change drills: 你好, 很好 (two third tones), 不是 (不 before a fourth tone), 不好 (no change);
     - each item has `hanzi`, `pinyin`, `spokenTones`, `writtenTones` when they differ, a meaning, and a note when there's a tone change.
   - **Introduction:** how tones work and why they change meaning, how pinyin maps to sounds, and pinyin as a pronunciation tool, not a replacement for characters.
   - **Card type `TONE_LISTEN`:**
     - hear a syllable or a two-syllable word, then pick the tone(s) on buttons or with keys 1 to 5;
     - checked automatically against `spokenTones`;
     - each item has audio in **both voices**, and the card picks one at random each time, so the learner hears more than one speaker.
   - **Migration:** a `tone_item` table, and `tone_item_id` added to `card` and `audio_clip`.
   - **Audio:** run the task 4 script on all tone items in both voices.
   - **Unit 0 is complete** when its tone cards have been introduced. They stay in the review queue afterwards.
   - *Done when:* all 20 tone pairs have items with audio in both voices; a wrong tone choice is logged as `AGAIN`; unit 1 opens after unit 0.

9. **Grammar**
   - **Data:** `backend/src/main/resources/data/grammar.json`. Each grammar point has:
     - `id`, `unit`, `title` (for example "想 + verb: want to"), `pattern` (`Subject + 想 + Verb (+ Object)`), a short `explanation` in plain English, an optional `contrastGroup` (for example `modal-verbs` for 想, 喜欢, 会, 能, 可以), and the grammar word(s) the pattern is about;
     - 3 to 5 `examples`, each with hanzi, pinyin with tone marks, an English translation and a `cloze`: the hidden word and 3 choices, chosen to target real mistakes (是 vs 很, 吗 vs 呢).
   - **Writing rules:**
     - examples use only words from the same unit or earlier units, plus names and numbers;
     - check this with a `WordSegmenter` in the `word` package: forward maximum matching against the `word` table, which at each position takes the longest word that matches. Task 10 reuses it;
     - a test fails if any part of an example is neither a word from that unit or an earlier one, an allowed name or number, nor punctuation;
     - start with the most useful HSK 1 patterns: 是, 很 + adjective, 有, 不 and 没 for negation, questions with 吗, 呢 and question words, 也, 想/喜欢/会/能/可以 + verb, 的, 了, 在 + place, measure words with 个, 太…了;
     - the user reviews the file before any audio is generated.
   - **Migrations:**
     - `grammar_point` table: the fields above, except the examples;
     - `grammar_example` table: `id`, `grammar_point_id`, `position`, `hanzi`, `pinyin`, `translation`, `cloze_answer`, `cloze_choices` (JSON);
     - add `grammar_example_id` to `card` and `audio_clip`, and extend their `CHECK` constraints.
   - **Card types**, one of each per example:

     | Type | Front | Back |
     |------|-------|------|
     | `GRAMMAR_MEANING` | the Chinese sentence, with audio | the translation, the pattern, the explanation |
     | `GRAMMAR_CLOZE` | the sentence with the word hidden (我___做饭), the translation, and the 3 choices (想 / 喜欢 / 会) | the full sentence, with audio |
     | `GRAMMAR_PRODUCE` | the English sentence: "Say it out loud in Chinese" | hanzi, pinyin, audio, the pattern |

     - Cloze: a wrong choice records `AGAIN` automatically; a right choice lets the learner grade `HARD`, `GOOD` or `EASY`.
     - `GRAMMAR_PRODUCE` follows the 4-day rule from task 5.
     - When a grammar point is introduced, show its explanation card (title, pattern, explanation, all examples with audio) once before its first card.
   - **Audio:** run the task 4 script on every example sentence.
   - **Frontend:**
     - the review screen supports the three grammar card types;
     - a `/grammar` page lists the grammar points that have been introduced, with their explanation and examples.
   - *Done when:*
     - every unit from unit 1 on has at least one grammar point, and the vocabulary test passes;
     - a cloze card with a wrong choice is logged as `AGAIN`;
     - grammar reviews come back in later units.

10. **Dialogues**
    - Migrations:
      - `dialogue` table: `id`, `unit_id`, `title`, `topic`;
      - `dialogue_line` table: `id`, `dialogue_id`, `position`, `speaker` (`A` or `B`), `hanzi`, `pinyin`, `translation`;
      - `dialogue_line_word` table: links each line to the words it uses;
      - `dialogue_question` table: `id`, `dialogue_id`, `question` (English), `choices` (JSON), `answer_index`;
      - `dialogue_listen` table: `dialogue_id`, `listened_at`, for the re-listening suggestion in task 12.
    - **Writing the dialogues:** `backend/src/main/resources/data/dialogues.json`.
      - **One per unit** from unit 1 on, 8 to 14 lines, between two speakers. It's longer than an example sentence and puts the unit's words and grammar into a real situation.
      - Topics follow the units: greetings, introducing yourself, family, numbers and age, time and dates, food and cooking, shopping and prices, asking the way, weather, school and work, hobbies…
      - Use natural spoken Mandarin, the way people really talk, not textbook sentences.
      - Use only words from the unit and earlier units, plus an allow-list in the same file for people's names and numbers.
      - Use each of the unit's grammar points at least once.
      - Each line has hanzi, pinyin with tone marks, and an English translation.
      - Add 3 to 5 multiple-choice comprehension questions per dialogue.
      - The user reviews the text before any audio is generated.
    - **Vocabulary check:**
      - split each line into words with the `WordSegmenter` from task 9;
      - store the result in `dialogue_line_word`;
      - a test fails if any part of a line is neither a word from that unit or an earlier one, an allowed name or number, nor punctuation.
    - **Audio:** run the task 4 script on the dialogue lines, at normal speed, with speaker A on the first voice and speaker B on the second.
    - **Frontend:**
      - the conversation page (`/units/:id/conversation`): a player that plays the lines one by one, with audio, and toggles for pinyin and translation; tapping a word shows its meaning;
      - a **conversation test** after the dialogue: answered immediately, with the score stored. Passing it (3 of 4) opens the next unit; the result says so, or how many answers are needed;
      - **available once the unit is open:** reachable from the path, the unit page and the library, any number of times; the test can be retaken.
    - *Done when:*
      - every unit from 1 on has a dialogue that passes the vocabulary test and uses all of the unit's grammar points;
      - every line has audio, and the quiz works;
      - a test checks that a locked unit's conversation can't be opened, and that passing a test opens the next unit.

11. **Conversation practice (optional)**
    - Dialogue lines become flashcards for extra practice. They live in the **`PRACTICE` queue**: they never count toward the main review queue, the daily numbers or unit progress.
    - **Card types:**

      | Type | Front | Back | Trains |
      |------|-------|------|--------|
      | `LINE_LISTEN` | the line's audio only | hanzi, pinyin, translation | understanding speech |
      | `LINE_RESPOND` | the previous line (audio and hanzi), "How do you reply?" | the actual reply, with audio | conversational reflexes |
      | `LINE_PRODUCE` | the English translation, "Say it out loud in Chinese" | hanzi, pinyin, audio | speaking |

      - `LINE_RESPOND` is only created for lines with `position > 1`; its prompt is the line just before it in the same dialogue.
      - Learners grade themselves with the same four grades.
    - **Schema:** a migration adds `dialogue_line_id` to `card` and extends the `CHECK` constraint.
    - **Creating cards:** the dialogue importer creates the three card types for every line, in the `PRACTICE` queue, without duplicates.
    - **Availability:** a dialogue's practice cards are available as soon as its unit is open.
    - **API:** `GET /api/practice/due?dialogueId=` serves the practice queue; `GET /api/reviews/due` never returns these cards.
    - **Frontend:**
      - a "Practise this conversation" button on the conversation page and in the library starts a session;
      - `LINE_LISTEN` plays automatically and hides all text until reveal;
      - `LINE_RESPOND` shows a two-line chat bubble layout.
    - *Done when:*
      - each line has its cards, and `LINE_RESPOND` exists only from the second line on;
      - a test shows that practice cards never appear in `GET /api/reviews/due` and never affect progress;
      - all three card types work from the keyboard alone.

12. **Dashboard**
    - Show:
      - the current unit and step;
      - cards due today, split into tones, words and grammar;
      - new words and grammar points left today;
      - a streak;
      - a forecast of reviews for the next 7 days.
    - **Listen again:** suggest one conversation from the library, the one heard longest ago (from `dialogue_listen`). It's optional and never counted as "due".
    - Optional conversation practice is shown separately and never counted as "due".
    - Served by `GET /api/stats`.
    - *Done when:* the numbers match what `/review` serves.

13. **FSRS scheduler**
    - Add an `FsrsScheduler` implementation of the `Scheduler` interface, with a target retention of 90 % (configurable).
    - Use the review history in `review_log` to check the change: replay past reviews with both schedulers and compare the predicted workload.
    - Switch the default only after the user agrees.
    - *Done when:* both schedulers pass the same interface tests, and a comparison report exists.

14. **Packaging**
   - A Gradle task builds the frontend and copies `dist/frontend/browser/` into `static/`.
   - A controller forwards any path that is not under `/api` and is not a file to `index.html`.
   - **Ports and data:** production (`java -jar`) uses port 8090 and `~/.huayuan`; `./gradlew bootRun` runs the `dev` profile on port 8080 with `backend/data/`. Both run at the same time, and building the jar never reinstalls `node_modules` under a running `ng serve`.
   - **Mac app:** `./gradlew macApp` builds `desktop/build/HuaYuan.app`: a Swift/WebKit window (`desktop/HuaYuan.swift`), the jar and a `jlink` Java 21 runtime. It starts the server on 8090 with `--huayuan.exit-with-parent=true` (the server stops when the app's pipe closes, even after a crash), shows a starting screen until `/api/path` answers, and stops the server on quit. A HuaYuan server already on 8090 is reused and left running.
   - *Done when:* `java -jar` serves both the app and the API on port 8090 while a dev backend runs on 8080, and deep links survive a reload. Opening `HuaYuan.app` shows the app in a window; quitting it, or killing it, stops its server.
