package com.ostapyrih.voltcraft.api;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiVersionTest {
    @Test
    void jarAndCodeCarryTheSameVersion() throws IOException {
        Properties gradle = new Properties();
        try (Reader in = Files.newBufferedReader(Path.of(System.getProperty("voltcraft.projectDir"), "gradle.properties"))) {
            gradle.load(in);
        }
        assertEquals(gradle.getProperty("api_version"), VoltcraftApi.VERSION);
    }
}
