/*
 *  Copyright 2014-present Stephen Colebourne
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.joda.collect.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.InvalidObjectException;
import java.io.Serializable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import org.joda.collect.grid.Grid.Cell;
import org.junit.Test;

/**
 * Test SparseImmutableGrid.
 */
public class TestSparseImmutableGrid extends AbstractTestImmutableGrid {

    @Override
    protected ImmutableGrid<String> createNonEmpty() {
        DenseGrid<String> hash = DenseGrid.create(2, 3);
        hash.put(0, 0, "Hello");
        hash.put(0, 1, "World");
        return ImmutableGrid.copyOf(hash);
    }

    //-----------------------------------------------------------------------
    @Test
    public void test_factory_copyOf_Grid() {
        SparseGrid<String> hash = SparseGrid.create(2, 3);
        hash.put(0, 0, "Hello");
        hash.put(0, 1, "World");
        ImmutableGrid<String> test = ImmutableGrid.copyOf(hash);
        assertEquals(2, test.rowCount());
        assertEquals(3, test.columnCount());
        checkGrid(test, 0, 0, "Hello", 0, 1, "World");
        assertEquals("[2x3:(0,0)=Hello, (0,1)=World]", test.toString());
    }

    @Test
    public void test_factory_copyOfDeriveCounts() {
        SparseGrid<String> hash = SparseGrid.create(2, 2);
        hash.put(0, 0, "Hello");
        hash.put(0, 1, "World");
        ImmutableGrid<String> test = ImmutableGrid.copyOfDeriveCounts(hash.cells());
        assertEquals(1, test.rowCount());
        assertEquals(2, test.columnCount());
        checkGrid(test, 0, 0, "Hello", 0, 1, "World");
        assertEquals("[1x2:(0,0)=Hello, (0,1)=World]", test.toString());
    }

    @Test
    public void test_deserialize_legacyUnsortedCells() throws Exception {
        SparseImmutableGrid<String> grid = new SparseImmutableGrid<>(2, 3, List.of(
                ImmutableCell.of(0, 0, "first"),
                ImmutableCell.of(0, 2, "middle"),
                ImmutableCell.of(1, 2, "last")));
        Field cellsField = SparseImmutableGrid.class.getDeclaredField("cells");
        cellsField.setAccessible(true);
        Cell<?>[] cells = (Cell<?>[]) cellsField.get(grid);
        Cell<?> first = cells[0];
        cells[0] = cells[2];
        cells[2] = first;
        Field keysField = SparseImmutableGrid.class.getDeclaredField("keys");
        keysField.setAccessible(true);
        long[] keys = (long[]) keysField.get(grid);
        long firstKey = keys[0];
        keys[0] = keys[2];
        keys[2] = firstKey;

        ImmutableGrid<?> copy = (ImmutableGrid<?>) deserialize(serialize(grid));
        assertEquals("first", copy.get(0, 0));
        assertEquals("middle", copy.get(0, 2));
        assertEquals("last", copy.get(1, 2));
        assertTrue(copy.contains(0, 0));
        assertFalse(copy.contains(1, 1));
        assertEquals(List.of(ImmutableCell.of(0, 0, "first"),
                ImmutableCell.of(0, 2, "middle"), ImmutableCell.of(1, 2, "last")),
                List.copyOf(copy.cells()));
    }

    @Test
    public void test_deserialize_rejectsInvalidCells() throws Exception {
        SparseImmutableGrid<String> grid = new SparseImmutableGrid<>(2, 3, List.of(
                ImmutableCell.of(0, 0, "first"), ImmutableCell.of(1, 2, "last")));
        Field cellsField = SparseImmutableGrid.class.getDeclaredField("cells");
        cellsField.setAccessible(true);
        Cell<?>[] cells = (Cell<?>[]) cellsField.get(grid);
        Field keysField = SparseImmutableGrid.class.getDeclaredField("keys");
        keysField.setAccessible(true);
        long[] keys = (long[]) keysField.get(grid);
        long lastKey = keys[1];
        keys[1] = keys[0];
        byte[] mismatchedKey = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(mismatchedKey));
        keys[1] = keys[0];
        cells[1] = ImmutableCell.of(0, 0, "duplicate");
        byte[] duplicate = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(duplicate));
        keys[1] = lastKey;
        cells[1] = new ImmutableCell<>(-1, 0, "invalid");
        byte[] invalid = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(invalid));
        cells[1] = new ImmutableCell<>(1, 2, null);
        byte[] nullValue = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(nullValue));
        cells[1] = new MutableCell<>(1, 2, "mutable");
        byte[] mutable = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(mutable));
        // a HashSet hashes the grid before deferred validation runs
        cells[1] = ImmutableCell.of(1, 2, "last");
        HashSet<Object> set = new HashSet<>(List.of(grid));
        cells[1] = null;
        byte[] nullCell = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(nullCell));
        byte[] nullCellInSet = serialize(set);
        assertThrows(InvalidObjectException.class, () -> deserialize(nullCellInSet));
    }

    @Test
    public void test_deserialize_cyclicFromCell() throws Exception {
        List<Object> values = new ArrayList<>();
        ImmutableCell<List<Object>> cell = ImmutableCell.of(1, 2, values);
        ImmutableGrid<List<Object>> grid = ImmutableGrid.copyOf(2, 3, List.of(cell));
        values.add(grid);

        ImmutableCell<?> copy = (ImmutableCell<?>) serializeDeserialize(cell);
        SparseImmutableGrid<?> copyGrid = (SparseImmutableGrid<?>) ((List<?>) copy.getValue()).get(0);
        assertSame(copy, copyGrid.cell(1, 2));

        setField(grid, "rowCount", 1);
        assertThrows(InvalidObjectException.class, () -> serializeDeserialize(cell));
    }

    @Test
    public void test_deserialize_legacyUnsortedCells_inHashSet() throws Exception {
        SparseImmutableGrid<String> grid = new SparseImmutableGrid<>(1, 2, List.of(
                ImmutableCell.of(0, 0, "first"), ImmutableCell.of(0, 1, "last")));
        setField(grid, "keys", new long[] {1, 0});
        setField(grid, "cells", new Cell<?>[] {ImmutableCell.of(0, 1, "last"), ImmutableCell.of(0, 0, "first")});

        // the set calls hashCode() on the grid before the whole graph has been read
        Set<?> copy = (Set<?>) serializeDeserialize(new HashSet<>(Set.of(grid)));
        ImmutableGrid<?> copyGrid = (ImmutableGrid<?>) copy.iterator().next();
        assertEquals(List.of(ImmutableCell.of(0, 0, "first"), ImmutableCell.of(0, 1, "last")),
                List.copyOf(copyGrid.cells()));
    }

    @Test
    public void test_deserialize_legacyUnsortedCells_inPriorityQueue() throws Exception {
        SparseImmutableGrid<Integer> grid1 = new SparseImmutableGrid<>(1, 2, List.of(
                ImmutableCell.of(0, 0, 1), ImmutableCell.of(0, 1, 2)));
        SparseImmutableGrid<Integer> grid2 = new SparseImmutableGrid<>(1, 2, List.of(
                ImmutableCell.of(0, 0, 3), ImmutableCell.of(0, 1, 4)));
        PriorityQueue<ImmutableGrid<Integer>> queue = new PriorityQueue<>(new FirstValueComparator());
        queue.add(grid1);
        queue.add(grid2);
        for (SparseImmutableGrid<Integer> grid : List.of(grid1, grid2)) {
            Cell<?>[] cells = grid.cells().toArray(new Cell<?>[0]);
            setField(grid, "keys", new long[] {1, 0});
            setField(grid, "cells", new Cell<?>[] {cells[1], cells[0]});
        }

        // the comparator calls get() before the whole graph has been read
        PriorityQueue<?> copy = (PriorityQueue<?>) serializeDeserialize(queue);
        assertEquals(2, copy.size());
        ImmutableGrid<?> first = (ImmutableGrid<?>) copy.peek();
        assertEquals(1, first.get(0, 0));
    }

    private static final class FirstValueComparator implements Comparator<ImmutableGrid<Integer>>, Serializable {
        @Override
        public int compare(ImmutableGrid<Integer> a, ImmutableGrid<Integer> b) {
            return Integer.compare(a.get(0, 0), b.get(0, 0));
        }
    }

    @Test
    public void test_deserialize_doesNotShareArrays() throws Exception {
        SparseImmutableGrid<String> grid = new SparseImmutableGrid<>(2, 3, List.of(ImmutableCell.of(0, 0, "first")));
        assertArrayNotShared(grid, "cells");
        assertArrayNotShared(grid, "keys");
    }

    //-----------------------------------------------------------------------
    @Test
    public void test_containsValue_Object() {
        SparseGrid<String> hash = SparseGrid.create(2, 3);
        hash.put(0, 0, "Hello");
        hash.put(0, 1, "World");
        ImmutableGrid<String> test = ImmutableGrid.copyOf(hash);
        assertEquals(true, test.containsValue("Hello"));
        assertEquals(true, test.containsValue("World"));
        assertEquals(false, test.containsValue("Spicy"));
        assertEquals(false, test.containsValue(""));
        assertEquals(false, test.containsValue(null));
        assertEquals(false, test.containsValue(Integer.valueOf(6)));
    }

    @SuppressWarnings("unlikely-arg-type")
    @Test
    public void test_equalsHashCode() {
        SparseGrid<String> hash = SparseGrid.create(2, 3);
        hash.put(0, 0, "Hello");
        hash.put(0, 1, "World");
        ImmutableGrid<String> test = ImmutableGrid.copyOf(hash);
        assertEquals(true, test.equals(test));
        assertEquals(true, test.equals(ImmutableGrid.copyOf(hash)));
        assertEquals(true, test.equals(hash));
        assertEquals(false, test.equals(null));
        assertEquals(false, test.equals(""));

        assertEquals(2 ^ Integer.rotateLeft(3, 16) ^ test.cells().hashCode(), test.hashCode());
    }

}
