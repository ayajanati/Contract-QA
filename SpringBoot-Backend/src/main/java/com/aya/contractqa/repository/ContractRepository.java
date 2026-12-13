package com.aya.contractqa.repository;

import com.aya.contractqa.entity.Contract;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContractRepository extends JpaRepository<Contract,Long> {

}
