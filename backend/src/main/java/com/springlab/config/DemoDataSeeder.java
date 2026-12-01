package com.springlab.config;

import com.springlab.labs.jpa.Department;
import com.springlab.labs.jpa.Employee;
import com.springlab.labs.transaction.Account;
import jakarta.persistence.EntityManager;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {
    private static final int DEPARTMENT_COUNT = 100;
    private static final int EMPLOYEES_PER_DEPARTMENT = 10;
    private final EntityManager entityManager;

    public DemoDataSeeder(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        entityManager.persist(new Account(1, "A", 1_000_000));
        entityManager.persist(new Account(2, "B", 1_000_000));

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
