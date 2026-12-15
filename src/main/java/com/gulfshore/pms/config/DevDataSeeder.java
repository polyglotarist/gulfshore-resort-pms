package com.gulfshore.pms.config;

import com.gulfshore.pms.entity.AppUser;
import com.gulfshore.pms.entity.Employee;
import com.gulfshore.pms.enums.Department;
import com.gulfshore.pms.enums.Role;
import com.gulfshore.pms.repository.AppUserRepository;
import com.gulfshore.pms.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile({"local", "demo"})
@Order(1) // before DemoDataSeeder, which needs these logins' employee records
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmployeeRepository employeeRepository;

    @Override
    public void run(String... args) {
        for (Role role : Role.values()) {
            String email = role.name().toLowerCase() + "@gulfshore.test";
            if (!userRepository.existsByEmail(email)) {
                AppUser user = new AppUser();
                user.setEmail(email);
                user.setPasswordHash(passwordEncoder.encode("Admin123!"));
                user.setRole(role);
                userRepository.save(user);
                log.info("Seeded user {}", email);
            }
        }

        userRepository.findAll().stream()
                .filter(u -> u.getRole() != Role.GUEST && !employeeRepository.existsByAppUserId(u.getId()))
                .forEach(u -> {
                    Employee e = new Employee();
                    e.setFirstName(u.getRole().name().charAt(0) + u.getRole().name().substring(1).toLowerCase());
                    e.setLastName("Tester");
                    e.setDepartment(switch (u.getRole()) {
                        case HOUSEKEEPER -> Department.HOUSEKEEPING;
                        case RECEPTIONIST -> Department.FRONT_OFFICE;
                        case FNB_STAFF -> Department.FOOD_AND_BEVERAGE;
                        case SPA_STAFF -> Department.SPA;
                        case CONCIERGE -> Department.CONCIERGE;
                        default -> Department.MANAGEMENT;
                    });
                    e.setPosition(u.getRole().name());
                    e.setAppUser(u);
                    employeeRepository.save(e);
                });
    }
}