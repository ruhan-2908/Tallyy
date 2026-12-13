package com.tally.repository;


import com.tally.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CustomerRepository extends JpaRepository<Customer,Long> {

    List<Customer> findByStoreId(Long storeId);

    @Query("""
            select customer from Customer customer
            where customer.store.id = :storeId
              and (lower(customer.fullName) like lower(concat('%', :keyword, '%'))
                or lower(coalesce(customer.email, '')) like lower(concat('%', :keyword, '%'))
                or lower(coalesce(customer.phone, '')) like lower(concat('%', :keyword, '%')))
            """)
    List<Customer> searchByStoreAndKeyword(
            @Param("storeId") Long storeId,
            @Param("keyword") String keyword);

}
