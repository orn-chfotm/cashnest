package com.cashnest.global.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

// skeleton: does nothing yet
@Component
@Profile("local")
public class LocalTestAccountInitializer implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) {
    }
}
