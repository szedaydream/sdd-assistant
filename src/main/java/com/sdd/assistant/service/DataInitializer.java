package com.sdd.assistant.service;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {
    private final InviteService inviteService;

    public DataInitializer(InviteService inviteService) {
        this.inviteService = inviteService;
    }

    @Override
    public void run(String... args) {
        inviteService.ensureConfiguredInvite();
    }
}
