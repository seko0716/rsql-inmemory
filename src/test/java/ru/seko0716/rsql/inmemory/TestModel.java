package ru.seko0716.rsql.inmemory;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Test fixture that mirrors the data set of rsql-jpa-specification (src/test/resources/import_*.sql).
 */
public final class TestModel {

    private TestModel() {
    }

    public enum Status {
        STARTED, ACTIVE, CANCELLED, FINISHED
    }

    public record Role(Integer id, String code) {
    }

    public record UserRolePK(Integer userId, Integer roleId) {
    }

    public record UserRole(UserRolePK id, Role role) {
    }

    public record City(Integer id, String name, City parent) {
    }

    public record Company(Integer id, String code, String name, List<String> tags, List<Status> statuses) {
    }

    public record User(Integer id, String name, UUID externalId, Company company, City city,
                       List<UserRole> userRoles, LocalDate createDate, Status status) {
    }

    public static final Role USER_ROLE = new Role(1, "user");
    public static final Role ADMIN_ROLE = new Role(2, "admin");

    public static final City MOON = new City(1, "Moon", null);
    public static final City HONG_KONG_SAR = new City(2, "Hong Kong SAR", null);
    public static final City HONG_KONG_ISLAND = new City(3, "Hong Kong Island", HONG_KONG_SAR);

    public static final Company HELLO_INC = new Company(1, "hello", "Hello Inc", List.of("startup", "tech"), List.of(Status.ACTIVE));
    public static final Company WORLD_INC = new Company(2, "World", "World Inc", List.of("concern"), List.of(Status.ACTIVE));
    public static final Company DEMO_CENTRAL = new Company(3, "demo", "Demo Central", List.of("tech"), List.of(Status.CANCELLED));
    public static final Company TEST_LAB = new Company(4, "Test", "Test Lab", List.of("tech"), List.of());
    public static final Company FAKE_COMPANY = new Company(5, "fake", "Fake Company", List.of("tech"), List.of());
    public static final Company EMPTY_COMPANY = new Company(6, "empty", "", List.of(), List.of());
    public static final Company NULL_COMPANY = new Company(7, "null", null, List.of(), List.of());

    public static final List<Company> COMPANIES = List.of(
            HELLO_INC, WORLD_INC, DEMO_CENTRAL, TEST_LAB, FAKE_COMPANY, EMPTY_COMPANY, NULL_COMPANY);

    public static final List<User> USERS = List.of(
            user(1, "January", UUID.fromString("11111111-1111-4111-8111-111111111111"), HELLO_INC, MOON, USER_ROLE, "2018-01-01", Status.STARTED),
            user(2, "February", null, HELLO_INC, HONG_KONG_SAR, USER_ROLE, "2018-02-01", Status.STARTED),
            user(3, "March", null, WORLD_INC, HONG_KONG_ISLAND, USER_ROLE, "2018-03-01", Status.STARTED),
            user(4, "April", null, WORLD_INC, null, USER_ROLE, "2018-04-01", Status.STARTED),
            user(5, "May", null, WORLD_INC, null, USER_ROLE, "2018-05-01", Status.STARTED),
            user(6, "June", null, WORLD_INC, null, USER_ROLE, "2018-06-01", Status.ACTIVE),
            user(7, "July", null, DEMO_CENTRAL, null, USER_ROLE, "2018-07-01", Status.ACTIVE),
            user(8, "August", null, DEMO_CENTRAL, null, USER_ROLE, "2018-08-01", Status.ACTIVE),
            user(9, "September", null, TEST_LAB, null, USER_ROLE, "2018-09-01", Status.ACTIVE),
            user(10, "October", UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"), FAKE_COMPANY, null, ADMIN_ROLE, "2018-10-01", Status.FINISHED),
            user(11, "November", null, FAKE_COMPANY, null, ADMIN_ROLE, "2018-11-01", Status.FINISHED),
            user(12, "December", null, FAKE_COMPANY, null, ADMIN_ROLE, "2018-12-01", Status.CANCELLED)
    );

    private static User user(Integer id, String name, UUID externalId, Company company, City city,
                             Role role, String createDate, Status status) {
        return new User(id, name, externalId, company, city,
                List.of(new UserRole(new UserRolePK(id, role.id()), role)),
                LocalDate.parse(createDate), status);
    }
}
