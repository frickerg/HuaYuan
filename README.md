# HuaYuan

A spaced-repetition app for learning Chinese: HSK 3.0 level 1 vocabulary, basic dialogues and pronunciation audio.

- `backend/`: Spring Boot REST API (Java, Gradle)
- `frontend/`: Angular single-page app

## The Mac app

```bash
cd backend && ./gradlew macApp     # builds the jar, then desktop/build/HuaYuan.app (about 80 MB)
```

Double-click `desktop/build/HuaYuan.app`, or drag it to Applications first. It opens a window, starts its own server
in the background, and stops it when you quit. It brings its own Java runtime, so nothing else needs to be installed.

- Progress is saved in `~/.huayuan/huayuan.mv.db`, shared with `java -jar`. Copy that file to back it up; quit first.
- The server's log is `~/.huayuan/app.log`.
- If a HuaYuan server already runs (`java -jar`), the window uses it and leaves it running.
- Building needs Java 21, Node.js with npm, and the Xcode Command Line Tools (`xcode-select --install`).

## Build the server only

Needs Java 21 (the build compiles with it; a newer JDK can run Gradle and the jar) and Node.js with npm.

```bash
cd backend && ./gradlew bootJar    # the Angular app and the API in one jar: backend/build/libs/huayuan.jar
java -jar backend/build/libs/huayuan.jar     # from the repository root; then open http://localhost:8090
```

- One process serves the app and the API, on this computer only (`127.0.0.1`): there is no login.
- Production uses port 8090 and `~/.huayuan`, so it runs alongside development at any time. Building while `npm start` runs is safe too.
- Days start at midnight in the computer's time zone. Set `--huayuan.zone=Asia/Tokyo` to choose one.
- Daily limits (8 words, 2 grammar points) are `huayuan.limits.*` in `application.properties`.
- `bootJar` doesn't run the tests: run `./gradlew test` first (see Test).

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
