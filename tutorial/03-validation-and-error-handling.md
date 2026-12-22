## Chapter 3: Validation and error handling

At the end of chapter 2, asking for a word that doesn't exist returned a `500`. The service threw `WordNotFoundException`, nothing caught it, and Spring treated it as a server crash. This chapter turns errors into proper responses.

### Core concept: declarative validation

**Bean Validation** (the `jakarta.validation` API) lets you describe the rules on the data itself, like a zod schema written as annotations:

```java
public record CreateWordRequest(@NotBlank @Size(max = 20) String hanzi, ...) {}
```

The annotations don't do anything on their own. Validation runs when you put **`@Valid`** in front of the `@RequestBody` parameter. Spring then checks the object *before* calling your method. If a rule fails, your method is never called: Spring throws `MethodArgumentNotValidException`, which becomes a `400 Bad Request`. Your controller code can assume the input is valid.

```
POST /api/words   {"hanzi": ""}
        │
        ▼
DispatcherServlet: JSON → CreateWordRequest, then @Valid checks the rules
        │
        ├── a rule fails ──► MethodArgumentNotValidException ──► 400 Bad Request
        │                    (your method is never called)
        ▼ all rules pass
WordController.create(request)   can assume the input is valid
```

Common constraints: `@NotNull`, `@NotBlank` (not null and not just spaces), `@Size(min, max)`, `@Min`/`@Max`, `@Email`, `@Pattern(regexp = ...)`.

### Core concept: central error handling

Instead of a try/catch in every controller method, Spring lets you handle exceptions in one place, like an Express error middleware (`app.use((err, req, res, next) => ...)`):

- A class marked **`@RestControllerAdvice`** applies to every controller.
- Each **`@ExceptionHandler(SomeException.class)`** method in it catches that exception type, from any controller, and returns the response to send.

So the service simply throws `WordNotFoundException` when a word is missing. It knows nothing about HTTP, and the advice decides that this exception means `404`.

```
WordService.get(99)        throw new WordNotFoundException(99)    knows nothing about HTTP
      │ the exception bubbles up
      ▼
WordController             doesn't catch it
      │
      ▼
ApiExceptionHandler        @ExceptionHandler(WordNotFoundException.class)
(@RestControllerAdvice)    turns it into a 404 ProblemDetail
      │
      ▼
client receives  404  {"title":"Not Found","status":404,"detail":"Word 99 not found"}
```

The response body uses **`ProblemDetail`** (RFC 9457), the standard JSON error format, built into Spring, with the content type `application/problem+json`:

  ```json
  {"type":"about:blank","title":"Not Found","status":404,"detail":"Word 99 not found"}
  ```

**`ResponseEntityExceptionHandler`** is a base class that already turns every built-in Spring MVC exception (bad JSON, wrong HTTP method, validation errors and so on) into a `ProblemDetail`. Your advice extends it and overrides only what it needs.

### Steps

1. Add the starter to `backend/build.gradle`, then reload Gradle in your IDE:

   ```groovy
   implementation 'org.springframework.boot:spring-boot-starter-validation'
   ```

2. Add constraints to `CreateWordRequest`:

   ```java
   package io.mugen.huayuan.word;

   import jakarta.validation.constraints.NotBlank;
   import jakarta.validation.constraints.Size;

   public record CreateWordRequest(
   		@NotBlank @Size(max = 20) String hanzi,
   		@NotBlank @Size(max = 60) String pinyin,
   		@NotBlank @Size(max = 255) String meaning) {
   }
   ```

3. In `WordController.create`, add `@Valid` (from `jakarta.validation.Valid`):

   ```java
   public ResponseEntity<WordResponse> create(@Valid @RequestBody CreateWordRequest request) {
   ```

4. Add `word/DuplicateWordException.java`:

   ```java
   package io.mugen.huayuan.word;

   public class DuplicateWordException extends RuntimeException {

   	public DuplicateWordException(String hanzi) {
   		super("Word " + hanzi + " already exists");
   	}
   }
   ```

   Throw it at the start of `WordService.create`:

   ```java
   boolean exists = words.values().stream().anyMatch(w -> w.hanzi().equals(request.hanzi()));
   if (exists) {
   	throw new DuplicateWordException(request.hanzi());
   }
   ```

5. Create `common/ApiExceptionHandler.java` (a new `common` package):

   ```java
   package io.mugen.huayuan.common;

   import java.util.Map;
   import java.util.stream.Collectors;

   import io.mugen.huayuan.word.DuplicateWordException;
   import io.mugen.huayuan.word.WordNotFoundException;

   import org.springframework.http.HttpHeaders;
   import org.springframework.http.HttpStatus;
   import org.springframework.http.HttpStatusCode;
   import org.springframework.http.ProblemDetail;
   import org.springframework.http.ResponseEntity;
   import org.springframework.validation.FieldError;
   import org.springframework.web.bind.MethodArgumentNotValidException;
   import org.springframework.web.bind.annotation.ExceptionHandler;
   import org.springframework.web.bind.annotation.RestControllerAdvice;
   import org.springframework.web.context.request.WebRequest;
   import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

   @RestControllerAdvice
   public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

   	@ExceptionHandler(WordNotFoundException.class)
   	ProblemDetail handleNotFound(WordNotFoundException ex) {
   		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
   	}

   	@ExceptionHandler(DuplicateWordException.class)
   	ProblemDetail handleDuplicate(DuplicateWordException ex) {
   		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
   	}

   	// Adds the failing fields to the 400 response: {"errors": {"hanzi": "must not be blank"}}
   	@Override
   	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
   			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
   		Map<String, String> errors = ex.getBindingResult().getFieldErrors().stream()
   				.collect(Collectors.toMap(FieldError::getField,
   						error -> String.valueOf(error.getDefaultMessage()),
   						(first, second) -> first));
   		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
   		problem.setProperty("errors", errors);
   		return ResponseEntity.badRequest().body(problem);
   	}
   }
   ```

### Check

```bash
curl -i localhost:8080/api/words/99                                   # 404 application/problem+json
curl -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"","pinyin":"x","meaning":"y"}'                      # 400 with "errors": {"hanzi": ...}
curl -i -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"茶","pinyin":"chá","meaning":"tea"}'                # 409
```

### Quiz 3

1. What happens, step by step, when a request with an invalid body reaches a `@Valid @RequestBody` parameter?
2. `@ControllerAdvice` vs `@RestControllerAdvice`? How would you limit an advice to some controllers only?
3. What is `ProblemDetail`, and why use a standard error format?
4. Why use exceptions plus an advice instead of returning `ResponseEntity.notFound()` from every controller method?
5. Where should validation live: in the DTO, in the service, or in the database? Is checking for a duplicate `hanzi` in the service enough, or can two requests still race past it?
6. What information should never leak into an error response?

---

