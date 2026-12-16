package io.mugen.huayuan;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class HuaYuanApplication {

	public static void main(String[] args) {
		SpringApplication.run(HuaYuanApplication.class, args);
	}

}
