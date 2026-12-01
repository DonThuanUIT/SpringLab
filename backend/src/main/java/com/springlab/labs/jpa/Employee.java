package com.springlab.labs.jpa;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "lab_employee",
       indexes = @Index(name = "idx_lab_employee_department", columnList = "department_id"))
public class Employee {
    @Id
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    protected Employee() {
    }

    public Employee(long id, String name, Department department) {
        this.id = id;
        this.name = name;
        this.department = department;
    }

    long id() {
        return id;
    }

    String name() {
        return name;
    }
}
