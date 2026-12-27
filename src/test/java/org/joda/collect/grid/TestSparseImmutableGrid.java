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
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.util.List;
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
        cells[1] = ImmutableCell.of(0, 0, "duplicate");
        byte[] duplicate = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(duplicate));
        cells[1] = new ImmutableCell<>(-1, 0, "invalid");
        byte[] invalid = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(invalid));
        cells[1] = new ImmutableCell<>(1, 2, null);
        byte[] nullValue = serialize(grid);
        assertThrows(InvalidObjectException.class, () -> deserialize(nullValue));
    }

    private static byte[] serialize(Object object) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(object);
        }
        return bytes.toByteArray();
    }

    private static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return input.readObject();
        }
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
