package com.logistics.messaging;

import java.util.List;

public final class Topics {
    public static final String INVENTORY_COMMANDS = "inventory.commands";
    public static final String INVENTORY_EVENTS = "inventory.events";
    public static final String SHIPPING_COMMANDS = "shipping.commands";
    public static final String SHIPPING_EVENTS = "shipping.events";
    public static final List<String> ALL = List.of(INVENTORY_COMMANDS, INVENTORY_EVENTS,
            SHIPPING_COMMANDS, SHIPPING_EVENTS);

    private Topics() {}
}
