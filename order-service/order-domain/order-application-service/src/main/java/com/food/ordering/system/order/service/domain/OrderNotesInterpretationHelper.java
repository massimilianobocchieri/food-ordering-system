package com.food.ordering.system.order.service.domain;

import com.food.ordering.system.domain.valueobject.OrderPreferences;
import com.food.ordering.system.order.service.domain.ports.output.ai.order.noteinterpreter.OrderNoteInterpreter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OrderNotesInterpretationHelper {

    private final OrderNoteInterpreter orderNoteInterpreter;

    public OrderNotesInterpretationHelper(OrderNoteInterpreter orderNoteInterpreter) {
        this.orderNoteInterpreter = orderNoteInterpreter;
    }

    public OrderPreferences interpret(String orderNotes) {
        if (orderNotes == null || orderNotes.isEmpty()) {
            return OrderPreferences.builder().build();
        }
        try {
            return orderNoteInterpreter.interpret(orderNotes);
        } catch (Exception e) {
            log.warn("Encountered error in AI Order Note Interpreter. Skipping order notes!");
            return OrderPreferences.builder().build();
        }
    }
}
