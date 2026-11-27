package ua.edu.nuos.termwork7;

import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Тестова база h2: таблиці з db/schema.sql і тестові дані з db/data.sql.
 * Рядки drop/create database і use пропускаються, бо їх розуміє лише mysql.
 * Таблиці створюються одразу разом із DataSource, щоб hibernate міг перевірити відповідність сутностей.
 */
@TestConfiguration
public class TestSchemaConfig {

    @Bean
    public DataSource dataSource(DataSourceProperties properties) throws IOException {
        DataSource dataSource = properties.initializeDataSourceBuilder().build();

        String sql = Files.readString(Path.of("db/schema.sql"), StandardCharsets.UTF_8);
        String tablesOnly = sql.substring(sql.indexOf("create table"));
        String data = Files.readString(Path.of("db/data.sql"), StandardCharsets.UTF_8);
        String dataOnly = data.substring(data.indexOf("insert into"));

        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                new ByteArrayResource(tablesOnly.getBytes(StandardCharsets.UTF_8)),
                new ByteArrayResource(dataOnly.getBytes(StandardCharsets.UTF_8)));
        populator.execute(dataSource);

        return dataSource;
    }
}
