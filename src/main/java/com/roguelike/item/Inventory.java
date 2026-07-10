package com.roguelike.item;

import java.util.ArrayList;
import java.util.List;

/** A simple capped bag of items. */
public class Inventory {
    public static final int CAPACITY = 20;
    private final List<Item> items = new ArrayList<>();

    public boolean isFull() { return items.size() >= CAPACITY; }
    public boolean isEmpty() { return items.isEmpty(); }
    public int size() { return items.size(); }
    public List<Item> items() { return items; }

    public boolean add(Item item) {
        if (isFull()) return false;
        items.add(item);
        return true;
    }

    public Item get(int index) {
        if (index < 0 || index >= items.size()) return null;
        return items.get(index);
    }

    public Item remove(int index) {
        if (index < 0 || index >= items.size()) return null;
        return items.remove(index);
    }

    public boolean remove(Item item) {
        return items.remove(item);
    }
}
