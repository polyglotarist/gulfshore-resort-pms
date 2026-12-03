package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.Employee;
import com.gulfshore.pms.enums.Department;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByAppUserEmail(String email);

    boolean existsByAppUserId(Long appUserId);

    Page<Employee> findByDepartment(Department department, Pageable pageable);
}
