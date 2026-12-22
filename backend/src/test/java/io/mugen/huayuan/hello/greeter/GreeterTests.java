package io.mugen.huayuan.hello.greeter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

/** Constructor injection pays off: plain Java with new, no Spring container. */
class GreeterTests {

    @Test
    void controllerWorksWithAFakeGreeter() {
        Greeter fake = name -> "fake " + name;

        assertEquals("fake Anna", new WelcomeController(fake).greet("Anna"));
    }

    @Test
    void germanGreetingDependsOnTheTime() {
        assertEquals("Guten Morgen, Anna!", greeterAt("2026-01-01T08:00:00Z").greet("Anna"));
        assertEquals("Guten Tag, Anna!", greeterAt("2026-01-01T14:00:00Z").greet("Anna"));
        assertEquals("Guten Abend, Anna!", greeterAt("2026-01-01T20:00:00Z").greet("Anna"));
    }

    private GermanGreeter greeterAt(String time) {
        return new GermanGreeter(Clock.fixed(Instant.parse(time), ZoneOffset.UTC)); // a clock that stands still
    }
}
