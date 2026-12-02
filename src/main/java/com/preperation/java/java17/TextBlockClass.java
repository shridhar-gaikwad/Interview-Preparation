package com.preperation.java.java17;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
/*
=======================================================================================================
                                Text Blocks (JEP 395 — Final)
=======================================================================================================
Text blocks are a way to define multi-line strings in a more readable and maintainable way.
They are introduced to eliminate the need for concatenation and escaping in multi-line strings.

Nothing is allowed on the same line after the opening """—content must begin on the next line.
*/
public class TextBlockClass {

//    public static void main(String[] args) {
//        @Query(value = """
//            SELECT o.id, o.status, o.total_amount
//            FROM orders o
//            WHERE o.customer_id = :customerId
//              AND o.status = 'COMPLETED'
//            ORDER BY o.created_at DESC
//            """, nativeQuery = true)
//        List<String> findCompletedOrders(@Param("customerId") Long customerId);
//    }

}