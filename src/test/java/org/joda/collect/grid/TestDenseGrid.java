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
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.fail;

import java.io.InvalidObjectException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.NoSuchElementException;
import org.joda.collect.grid.Grid.Cell;
import org.junit.Test;

/**
 * Test DenseGrid.
 */
public class TestDenseGrid extends AbstractTestMutableGrid {

    @Override
    protected Grid<String> create3x3() {
        return DenseGrid.create(3, 3);
    }

    @Override
    protected Grid<String> create(int rowCount, int columnCount) {
        return DenseGrid.create(rowCount, columnCount);
    }

    @Override
    protected Grid<String> create(Grid<String> grid) {
        return DenseGrid.create(grid);
    }

    //-----------------------------------------------------------------------
    @Test
    public void test_create_Grid_fromDenseImutable() {
        SparseGrid<String> base = SparseGrid.create(2, 2);
        base.put(0, 0, "Hello");
        base.put(1, 0, "World");
        ImmutableGrid<String> imm = ImmutableGrid.copyOf(base);
        DenseGrid<String> test = DenseGrid.create(imm);
        checkGrid(test, 0, 0, "Hello", 1, 0, "World");
    }

    @Test
    public void test_create_array2D() {
        String[][] array = new String[][] {
                {"Hello", "World"},
                {null},
        };
        DenseGrid<String> test = DenseGrid.create(array);
        checkGrid(test, 0, 0, "Hello", 0, 1, "World");
    }

    @Test
    public void test_create_array2D_empty() {
        String[][] array = new String[][] {};
        DenseGrid<String> test = DenseGrid.create(array);
        checkGrid(test);
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_create_array2D_null() {
        DenseGrid.create((String[][]) null);
    }

    @Test
    public void test_create_capacityOverflow() {
        assertThrows(IllegalArgumentException.class, () -> DenseGrid.create(65536, 65536));
        assertThrows(IllegalArgumentException.class, () -> DenseGrid.create(65536, 65537));
        assertThrows(IllegalArgumentException.class, () -> DenseGrid.create(50000, 50000));
    }

    @Test
    public void test_row_rectangular() {
        DenseGrid<String> wide = DenseGrid.create(new String[][] {
                {"a", "b", "c"}, {"d", "e", "f"}
        });
        assertEquals(Arrays.asList("d", "e", "f"), wide.row(1));
        assertEquals("e", wide.row(1).set(1, "changed"));
        assertEquals("changed", wide.get(1, 1));
        assertEquals("c", wide.get(0, 2));

        DenseGrid<String> tall = DenseGrid.create(new String[][] {
                {"a", "b"}, {"c", "d"}, {"e", "f"}
        });
        assertEquals(Arrays.asList("e", "f"), tall.row(2));
        assertEquals("f", tall.row(2).set(1, null));
        assertEquals(null, tall.get(2, 1));
        assertEquals(5, tall.size());
    }

    //-----------------------------------------------------------------------
    @Test
    public void test_rowCount_columnCount() {
        Grid<String> test = create3x3();
        test.put(0, 0, "Hello");
        test.put(0, 1, "World");
        assertEquals(3, test.rowCount());
        assertEquals(3, test.columnCount());
    }

    @Test
    public void test_rowCount_columnCount_empty() {
        Grid<String> test = create3x3();
        assertEquals(3, test.rowCount());
        assertEquals(3, test.columnCount());
    }

    @Test
    public void test_cells_iterator_exhausted_after_external_change() {
        DenseGrid<String> test = DenseGrid.create(1, 3);
        test.put(0, 1, "first");
        test.put(0, 2, "second");
        Iterator<Cell<String>> it = test.cells().iterator();
        assertEquals("first", it.next().getValue());
        test.remove(0, 2);
        test.put(0, 0, "earlier");
        try {
            it.next();
            fail("Expected NoSuchElementException");
        } catch (NoSuchElementException ex) {
            // expected
        }
        it.remove();
        assertEquals(false, test.contains(0, 1));
    }

    @Test
    public void test_cells_iterator_after_visited_cell_removed() {
        DenseGrid<String> test = DenseGrid.create(1, 3);
        test.put(0, 0, "first");
        test.put(0, 1, "second");
        test.put(0, 2, "third");
        Iterator<Cell<String>> it = test.cells().iterator();
        assertEquals("first", it.next().getValue());
        assertEquals("second", it.next().getValue());
        test.remove(0, 0);
        assertEquals(true, it.hasNext());
        assertEquals("third", it.next().getValue());
        assertEquals(false, it.hasNext());
    }

    @Test
    public void test_cells_iterator_sees_changes_after_hasNext() {
        DenseGrid<String> test = DenseGrid.create(1, 3);
        test.put(0, 0, "first");
        test.put(0, 1, "removed");
        Iterator<Cell<String>> it = test.cells().iterator();
        assertEquals("first", it.next().getValue());
        assertEquals(true, it.hasNext());
        test.remove(0, 1);
        assertEquals(false, it.hasNext());
        test.put(0, 2, "added");
        assertEquals(true, it.hasNext());
        assertEquals("added", it.next().getValue());
        assertEquals(false, it.hasNext());
    }

    @Test
    public void test_deserialize_validates() throws Exception {
        assertArrayNotShared(createForStream(), "values");
        assertInvalidStream("size", 4);
        assertInvalidStream("columnCount", 0);
        assertInvalidStream("rowCount", -2);
        assertInvalidStream("values", new Object[] {"a", "b", "c"});
        assertInvalidStream("values", new String[] {"a", "b", "c", null});
        assertInvalidStream("values", null);
    }

    private static Grid<String> createForStream() {
        return DenseGrid.create(new String[][] {{"a", "b"}, {"c", null}});
    }

    private static void assertInvalidStream(String fieldName, Object value) throws Exception {
        Grid<String> grid = createForStream();
        setField(grid, fieldName, value);
        assertThrows(InvalidObjectException.class, () -> serializeDeserialize(grid));
    }

    //-----------------------------------------------------------------------
    @Test(expected = IndexOutOfBoundsException.class)
    public void test_put_rowTooBig() {
        DenseGrid<String> test = DenseGrid.create(2, 2);
        test.put(3, 1, "Hello");
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_put_columnTooBig() {
        DenseGrid<String> test = DenseGrid.create(2, 2);
        test.put(1, 3, "Hello");
    }

}
