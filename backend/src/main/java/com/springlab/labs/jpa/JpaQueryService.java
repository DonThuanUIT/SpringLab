package com.springlab.labs.jpa;

import java.util.Comparator;
import java.util.List;

import jakarta.persistence.EntityManager;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("demo | seminar")
class JpaQueryService {
    private final EntityManager entityManager;

    JpaQueryService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public Dataset dataset() {
        List<Long> counts = entityManager.createQuery("""
                select count(e)
                from Department d left join d.employees e
                group by d.id
                """, Long.class).getResultList();
        long perDepartment = counts.isEmpty() ? 0 : counts.getFirst();
        if (counts.stream().anyMatch(count -> count != perDepartment)) {
            throw new IllegalStateException("The JPA demo seed no longer has a uniform department size");
        }
        return new Dataset(counts.size(), perDepartment, counts.stream().mapToLong(Long::longValue).sum());
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public List<DepartmentData> naive(int departmentCount) {
        return entityManager.createQuery("""
                select d from Department d where d.id <= :n order by d.id
                """, Department.class)
                .setParameter("n", (long) departmentCount)
                .getResultList().stream()
                .map(JpaQueryService::toData)
                .toList();
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public List<DepartmentData> joinFetch(int departmentCount) {
        return entityManager.createQuery("""
                select distinct d from Department d left join fetch d.employees
                where d.id <= :n order by d.id
                """, Department.class)
                .setParameter("n", (long) departmentCount)
                .getResultList().stream()
                .map(JpaQueryService::toData)
                .toList();
    }

    private static DepartmentData toData(Department department) {
        // Mapping inside the transaction initializes the lazy collection for each naive result.
        List<EmployeeData> employees = department.employees().stream()
                .map(employee -> new EmployeeData(employee.id(), employee.name()))
                .sorted(Comparator.comparingLong(EmployeeData::id))
                .toList();
        return new DepartmentData(department.id(), department.name(), employees);
    }

    record Dataset(int departmentCount, long employeesPerDepartment, long employeeCount) {
    }

    record DepartmentData(long id, String name, List<EmployeeData> employees) {
    }

    record EmployeeData(long id, String name) {
    }
}
