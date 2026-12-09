package org.touragency.model;

import lombok.Getter;
import lombok.ToString;
import lombok.AllArgsConstructor;

@Getter
@ToString
@AllArgsConstructor
public class Option {

    private final String name;
    private final double price;
}
