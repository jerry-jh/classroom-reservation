package com.example.newcomin.migration;

import com.example.newcomin.NewcominApplication;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MySQLContainer;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 배포 설정(prod)으로 앱 전체를 켜서, Flyway가 새 DB와 기존 DB에서 제대로 동작하는지 본다. (웹 포트는 열지 않는다)
class FlywayMigrationMySqlTest {

    static final String PASSWORD = "test";
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4").withPassword(PASSWORD);

    @BeforeAll
    static void start() {
        MYSQL.start();
    }

    @AfterAll
    static void stop() {
        MYSQL.stop();
    }

    @Test
    void 빈_DB에는_테이블을_만들고_엔티티와_맞는지_확인한다() {
        JdbcTemplate db = createDatabase("fresh");

        // ddl-auto=validate라서, 테이블이 엔티티와 다르면 여기서 켜지지 않는다.
        startProd("fresh", false);
        assertThat(db.queryForObject("select version()", String.class)).startsWith("8.4");
        assertThat(history(db)).containsExactly("1 SQL true");

        // 다시 켜도 같은 마이그레이션을 또 실행하지 않는다.
        startProd("fresh", false);
        assertThat(history(db)).containsExactly("1 SQL true");
    }

    // validate는 유니크나 외래 키가 빠진 것을 못 잡는다. 그래서 Hibernate가 만든 것과 직접 비교한다.
    @Test
    void 마이그레이션이_만든_스키마가_기존_스키마와_같다() {
        JdbcTemplate migrated = createDatabase("migrated");
        startProd("migrated", false);
        JdbcTemplate hibernate = createDatabase("hibernate");
        startWithDdlUpdate("hibernate");

        assertThat(schema(migrated)).isNotEmpty().isEqualTo(schema(hibernate));
    }

    @Test
    void 데이터가_있는_기존_DB는_허락_없이_건드리지_않고_허락하면_데이터를_지킨다() {
        JdbcTemplate db = createDatabase("existing");
        startWithDdlUpdate("existing");
        db.update("insert into users (user_email, user_name, user_role) values ('old@example.com', '기존회원', 'STUDENT')");

        // 기본값: 관리 기록이 없는 DB를 보면 멈춘다. 데이터와 테이블은 그대로다.
        assertThatThrownBy(() -> startProd("existing", false)).hasStackTraceContaining("no schema history table");
        assertThat(db.queryForObject("select count(*) from users", Long.class)).isEqualTo(1);

        // 허락하면 V1은 이미 적용된 것으로 기록만 하고 실행하지 않는다.
        startProd("existing", true);
        assertThat(history(db)).containsExactly("1 BASELINE true");
        assertThat(db.queryForList("select user_name from users", String.class)).containsExactly("기존회원");

        // 한 번 넘어간 뒤에는 허락 없이도 켜진다.
        startProd("existing", false);
    }

    static JdbcTemplate createDatabase(String name) {
        root("mysql").execute("create database " + name);
        return root(name);
    }

    static JdbcTemplate root(String database) {
        return new JdbcTemplate(new DriverManagerDataSource(url(database), "root", PASSWORD));
    }

    static String url(String database) {
        return "jdbc:mysql://" + MYSQL.getHost() + ":" + MYSQL.getMappedPort(3306) + "/" + database;
    }

    static void startProd(String database, boolean baseline) {
        start(database, "spring.profiles.active=docker,prod",
                "spring.flyway.baseline-on-migrate=" + baseline);
    }

    static void startWithDdlUpdate(String database) {
        start(database, "spring.profiles.active=docker", "spring.jpa.hibernate.ddl-auto=update");
    }

    static void start(String database, String... options) {
        new WebApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer()) // application-*.properties를 읽는다
                .withUserConfiguration(NewcominApplication.class)
                .withPropertyValues(options)
                .withPropertyValues(
                        "spring.datasource.url=" + url(database),
                        "spring.datasource.username=root",
                        "spring.datasource.password=" + PASSWORD,
                        "spring.datasource.hikari.maximum-pool-size=3")
                .run(context -> {
                    if (context.getStartupFailure() != null) throw new IllegalStateException(context.getStartupFailure());
                });
    }

    static List<String> history(JdbcTemplate db) {
        return db.queryForList("select concat(version, ' ', type, ' ', if(success, 'true', 'false')) "
                + "from flyway_schema_history order by installed_rank", String.class);
    }

    // 컬럼(종류, null 허용, 자동 증가), 인덱스, 외래 키를 이름까지 모은다. 컬럼 순서는 보지 않는다.
    static List<String> schema(JdbcTemplate db) {
        List<String> all = new ArrayList<>();
        all.addAll(db.queryForList("select concat_ws(' ', table_name, column_name, column_type, is_nullable, "
                + "coalesce(column_default, '-'), extra, coalesce(collation_name, '-')) from information_schema.columns "
                + "where table_schema = database() and table_name <> 'flyway_schema_history' order by 1", String.class));
        all.addAll(db.queryForList("select concat_ws(' ', table_name, index_name, seq_in_index, column_name, non_unique) "
                + "from information_schema.statistics "
                + "where table_schema = database() and table_name <> 'flyway_schema_history' order by 1", String.class));
        all.addAll(db.queryForList("select concat_ws(' ', table_name, constraint_name, column_name, "
                + "referenced_table_name, referenced_column_name) from information_schema.key_column_usage "
                + "where table_schema = database() and referenced_table_name is not null order by 1", String.class));
        return all;
    }
}
