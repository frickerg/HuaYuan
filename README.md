# HuaYuan

A spaced-repetition app for learning Chinese: HSK 3.0 level 1 vocabulary, basic dialogues and pronunciation audio.

- `backend/`: Spring Boot REST API (Java, Gradle)
- `frontend/`: Angular single-page app

## Run

```bash
cd backend  && ./gradlew bootRun    # API on http://localhost:8080
cd frontend && npm start            # UI on http://localhost:4200, forwards /api to the backend
```

## Test

```bash
cd backend  && ./gradlew test
cd frontend && npm test
```

## Docs

- [tutorial/](tutorial/00-introduction.md): a step-by-step refresher of Spring Boot and Angular core concepts that builds the app's foundation.
- [TODO.md](TODO.md): the plan for building the app on top of it.
- [AUDIO.md](AUDIO.md): choosing the text-to-speech voice for the pronunciation audio.
