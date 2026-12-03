package com.springlab.config;

import com.springlab.labs.jpa.Department;
import com.springlab.labs.jpa.Employee;
import com.springlab.labs.transaction.Account;
import jakarta.persistence.EntityManager;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo | seminar")
public class DemoDataSeeder implements ApplicationRunner {
    private static final int DEPARTMENT_COUNT = 100;
    private static final int EMPLOYEES_PER_DEPARTMENT = 10;
    private final EntityManager entityManager;

    private final Environment environment;

    public DemoDataSeeder(EntityManager entityManager, Environment environment) {
        this.entityManager = entityManager;
        this.environment = environment;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!environment.matchesProfiles("seminar")) {
            entityManager.persist(new Account(Account.DEBIT_ID, "A", Account.INITIAL_BALANCE));
            entityManager.persist(new Account(Account.CREDIT_ID, "B", Account.INITIAL_BALANCE));
        }

        // Contiguous department IDs let both future fetch strategies select the same prefix.
        for (long departmentId = 1; departmentId <= DEPARTMENT_COUNT; departmentId++) {
            Department department = new Department(departmentId, "Department " + departmentId);
            entityManager.persist(department);

            for (int position = 1; position <= EMPLOYEES_PER_DEPARTMENT; position++) {
                long employeeId = (departmentId - 1) * EMPLOYEES_PER_DEPARTMENT + position;
                entityManager.persist(new Employee(employeeId, "Employee " + employeeId, department));
            }
        }
    }
}
