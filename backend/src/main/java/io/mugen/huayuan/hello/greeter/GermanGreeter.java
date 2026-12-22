package io.mugen.huayuan.hello.greeter;

import java.time.Clock;
import java.time.LocalTime;

import org.springframework.stereotype.Service;

@Service
public class GermanGreeter implements Greeter {
    private final Clock clock;

    public GermanGreeter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public String greet(String name) {
        int hour = LocalTime.now(clock).getHour(); // per request
        String greeting = hour < 11 ? "Guten Morgen" : hour < 18 ? "Guten Tag" : "Guten Abend";
        return greeting + ", " + name + "!";
    }
}
