# HuaYuan

A spaced-repetition app for learning Chinese: HSK 3.0 level 1 vocabulary, basic dialogues and pronunciation audio.

- `backend/`: Spring Boot REST API (Java, Gradle)
- `frontend/`: Angular single-page app

## Build for production

Needs Java 21 installed (the build compiles with it; a newer JDK can run Gradle and the jar) and Node.js with npm.

```bash
cd backend
./gradlew bootJar        # runs npm ci and the Angular production build, then packs both into one jar
```

The result is `backend/build/libs/huayuan.jar` (about 27 MB). It contains everything: copy it anywhere.
`bootJar` doesn't run the tests: run `./gradlew test` first (see Test).

## Use it

```bash
java -jar backend/build/libs/huayuan.jar     # from the repository root; then open http://localhost:8090
```

- One process serves the app and the API, on this computer only (`127.0.0.1`): there is no login.
- Progress is saved in `~/.huayuan/huayuan.mv.db`. Copy that file to back it up; stop the app first.
- It runs alongside development at any time: different port (8090), different database. Building the jar while `npm start` runs is safe too.
- Days start at midnight in the computer's time zone. Set `--huayuan.zone=Asia/Tokyo` to choose one.
- Daily limits (8 words, 2 grammar points) are `huayuan.limits.*` in `application.properties`.

## Develop

```bash
cd backend  && ./gradlew bootRun    # dev profile: API on http://localhost:8080, data in backend/data/
cd frontend && npm start            # UI on http://localhost:4200, reloads on save, forwards /api to the backend
```

Development never touches your real progress (`~/.huayuan`): delete `backend/data/` for a fresh learner. Demo tools ("Skip to tomorrow", "Reset progress") are off; to try them on a throwaway learner:

```bash
./gradlew bootRun --args='--huayuan.demo-tools=true --spring.datasource.url=jdbc:h2:mem:demo'
```

## Test

```bash
cd backend  && ./gradlew test
cd frontend && npm test
```

## Docs

- [TUTORIAL.md](TUTORIAL.md): a step-by-step refresher of Spring Boot and Angular core concepts that builds the app's foundation.
- [TODO.md](TODO.md): the plan for building the app on top of it.
- [AUDIO.md](AUDIO.md): choosing the text-to-speech voice for the pronunciation audio.
