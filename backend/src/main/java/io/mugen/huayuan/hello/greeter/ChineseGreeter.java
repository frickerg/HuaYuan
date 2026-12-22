package io.mugen.huayuan.hello.greeter;

import org.springframework.stereotype.Service;

@Service
public class ChineseGreeter implements Greeter {
    @Override
    public String greet(String name) {
        return "你好, " + name + "!";
    }
}
