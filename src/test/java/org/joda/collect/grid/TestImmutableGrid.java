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

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.joda.collect.grid.Grid.Cell;
import org.junit.Test;

/**
 * Test ImmutableGrid factories.
 */
public class TestImmutableGrid extends AbstractTestGrid {

    @Test
    public void test_emptyAndSingleton_cells_contains_null() {
        assertFalse(ImmutableGrid.of().cells().contains(null));
        assertFalse(ImmutableGrid.of("value").cells().contains(null));
        assertThrows(UnsupportedOperationException.class, () -> ImmutableGrid.of().cells().remove(null));
        assertThrows(UnsupportedOperationException.class, () -> ImmutableGrid.of("value").cells().remove(null));
    }

    @Test
    public void test_copyOf_Grid_alreadyImmutable() {
        SparseGrid<String> hash = SparseGrid.create(2, 3);
        hash.put(0, 0, "Hello");
        hash.put(0, 1, "World");
        ImmutableGrid<String> base = ImmutableGrid.copyOf(hash);
        ImmutableGrid<String> test = ImmutableGrid.copyOf(base);
        assertSame(base, test);
    }

    @Test
    public void test_copyOf_Grid_largeCapacity() {
        for (int[] dimensions : new int[][] {{65536, 65536}, {65536, 65537}, {50000, 50000}}) {
            int rows = dimensions[0];
            int columns = dimensions[1];
            SparseGrid<String> source = SparseGrid.create(rows, columns);
            assertFalse(ImmutableGrid.copyOf(source).isFull());
            source.put(0, 0, "first");
            assertFalse(ImmutableGrid.copyOf(source).isFull());
            source.put(rows - 1, columns - 1, "last");
            ImmutableGrid<String> copy = ImmutableGrid.copyOf(source);
            assertTrue(copy instanceof SparseImmutableGrid);
            assertFalse(copy.isFull());
            assertEquals(2, copy.size());
            assertEquals("first", copy.get(0, 0));
            assertEquals("last", copy.get(rows - 1, columns - 1));
        }
    }

    @Test
    public void test_copyOf_Grid_size0() {
        SparseGrid<String> hash = SparseGrid.create(2, 3);
        ImmutableGrid<String> test = ImmutableGrid.copyOf(hash);
        assertEquals(2, test.rowCount());
        assertEquals(3, test.columnCount());
        checkGrid(test);
        assertEquals(true, test instanceof EmptyGrid);
    }

    @Test
    public void test_copyOf_Grid_size1() {
        SparseGrid<String> hash = SparseGrid.create(2, 3);
        hash.put(0, 1, "Hello");
        ImmutableGrid<String> test = ImmutableGrid.copyOf(hash);
        assertEquals(2, test.rowCount());
        assertEquals(3, test.columnCount());
        checkGrid(test, 0, 1, "Hello");
        assertEquals(true, test instanceof SingletonGrid);
    }

    @Test
    public void test_copyOf_Grid_userGridImplementationSize1() {
        ImmutableGrid<String> test = ImmutableGrid.copyOf(new MockSingletonGrid(2, 3, 0, 1, "Hello"));
        assertEquals(2, test.rowCount());
        assertEquals(3, test.columnCount());
        checkGrid(test, 0, 1, "Hello");
        assertEquals(true, test instanceof SingletonGrid);
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_Grid_badGrid_negativeRowCount() {
        ImmutableGrid.copyOf(new MockSingletonGrid(-2, 3, 0, 1, "World"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_Grid_badGrid_negativeColumnCount() {
        ImmutableGrid.copyOf(new MockSingletonGrid(2, -3, 0, 1, "World"));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_Grid_badGrid_negativeRow() {
        ImmutableGrid.copyOf(new MockSingletonGrid(2, 2, -1, 2, "Hello"));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_Grid_badGrid_negativeColumn() {
        ImmutableGrid.copyOf(new MockSingletonGrid(2, 2, 1, -2, "Hello"));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_Grid_badGrid_rowEqualRowCount() {
        ImmutableGrid.copyOf(new MockSingletonGrid(1, 1, 1, 0, "World"));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_Grid_badGrid_columnEqualColumnCount() {
        ImmutableGrid.copyOf(new MockSingletonGrid(1, 1, 0, 1, "World"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_Grid_badGrid_nullValue() {
        ImmutableGrid.copyOf(new MockSingletonGrid(2, 2, 1, 2, null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_Grid_null() {
        ImmutableGrid.copyOf((Grid<String>) null);
    }

    //-----------------------------------------------------------------------
    @Test
    public void test_copyOf_intIntCell() {
        ImmutableGrid<String> test = ImmutableGrid.copyOf(2, 3, ImmutableCell.of(0, 1, "Hello"));
        assertEquals(2, test.rowCount());
        assertEquals(3, test.columnCount());
        checkGrid(test, 0, 1, "Hello");
        assertEquals(true, test instanceof SingletonGrid);
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_intIntCell_negativeRowCount() {
        ImmutableGrid.copyOf(-2, 3, new MockCell(0, 1, "World"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_intIntCell_negativeColumnCount() {
        ImmutableGrid.copyOf(2, -3, new MockCell(0, 1, "World"));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_intIntCell_negativeRow() {
        ImmutableGrid.copyOf(2, 2, new MockCell(-1, 2, "Hello"));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_intIntCell_negativeColumn() {
        ImmutableGrid.copyOf(2, 2, new MockCell(1, -2, "Hello"));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_intIntCell_rowEqualRowCount() {
        ImmutableGrid.copyOf(1, 1, new MockCell(1, 0, "World"));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_intIntCell_columnEqualColumnCount() {
        ImmutableGrid.copyOf(1, 1, new MockCell(0, 1, "World"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_intIntCell_nullValue() {
        ImmutableGrid.copyOf(2, 2, new MockCell(0, 1, null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_intIntCell_null() {
        ImmutableGrid.copyOf(2, 2, (Cell<String>) null);
    }

    //-----------------------------------------------------------------------
    @Test
    public void test_copyOf_intIntCells() {
        ImmutableGrid<String> test = ImmutableGrid.copyOf(2, 3, ImmutableList.of(ImmutableCell.of(0, 1, "Hello"), ImmutableCell.of(0, 2, "World")));
        assertEquals(2, test.rowCount());
        assertEquals(3, test.columnCount());
        checkGrid(test, 0, 1, "Hello", 0, 2, "World");
    }

    @Test
    public void test_copyOf_intIntCells_unsorted() {
        List<Cell<String>> cells = List.of(
                ImmutableCell.of(3, 3, "last"),
                ImmutableCell.of(0, 0, "first"),
                ImmutableCell.of(2, 2, "middle"));
        ImmutableGrid<String> test = ImmutableGrid.copyOf(4, 4, cells);
        assertEquals("first", test.get(0, 0));
        assertEquals("middle", test.get(2, 2));
        assertEquals("last", test.get(3, 3));
        assertTrue(test.contains(3, 3));
        assertEquals(ImmutableCell.of(3, 3, "last"), test.cell(3, 3));
        assertEquals(List.of("first", "middle", "last"), new ArrayList<>(test.values()));
        assertEquals(List.of(cells.get(1), cells.get(2), cells.get(0)), new ArrayList<>(test.cells()));

        SparseGrid<String> expected = SparseGrid.create(4, 4);
        expected.put(0, 0, "first");
        expected.put(2, 2, "middle");
        expected.put(3, 3, "last");
        assertTrue(test.equals(expected));
        assertTrue(expected.equals(test));
        assertEquals(expected.hashCode(), test.hashCode());
    }

    @Test
    public void test_copyOf_Grid_unsortedCells() {
        Set<Cell<String>> unordered = new LinkedHashSet<>(List.of(
                ImmutableCell.of(3, 3, "last"),
                ImmutableCell.of(0, 0, "first"),
                ImmutableCell.of(2, 2, "middle")));
        ImmutableGrid<String> test = ImmutableGrid.copyOf(grid(4, 4, unordered));
        assertEquals("first", test.get(0, 0));
        assertEquals("middle", test.get(2, 2));
        assertEquals("last", test.get(3, 3));
    }

    @Test
    public void test_copyOf_Grid_duplicateCoordinates() {
        Set<Cell<String>> duplicates = new LinkedHashSet<>(List.of(
                ImmutableCell.of(0, 0, "first"),
                ImmutableCell.of(0, 0, "different")));
        assertThrows(IllegalArgumentException.class, () -> ImmutableGrid.copyOf(grid(2, 2, duplicates)));
        assertThrows(IllegalArgumentException.class, () -> ImmutableGrid.copyOf(grid(4, 4, duplicates)));
    }

    private static Grid<String> grid(int rows, int columns, Set<Cell<String>> cells) {
        return new AbstractGrid<>() {
            @Override
            public int rowCount() {
                return rows;
            }

            @Override
            public int columnCount() {
                return columns;
            }

            @Override
            public Set<Cell<String>> cells() {
                return cells;
            }

            @Override
            public void clear() {
                throw new UnsupportedOperationException();
            }

            @Override
            public void put(int row, int column, String value) {
                throw new UnsupportedOperationException();
            }

            @Override
            public void putAll(Grid<? extends String> grid) {
                throw new UnsupportedOperationException();
            }

            @Override
            public boolean remove(int row, int column) {
                throw new UnsupportedOperationException();
            }
        };
    }

    @Test
    public void test_copyOf_duplicateCoordinates() {
        Cell<String> first = ImmutableCell.of(1, 1, "first");
        Cell<String> different = ImmutableCell.of(1, 1, "different");
        assertThrows(IllegalArgumentException.class, () -> ImmutableGrid.copyOf(2, 2, List.of(first, first)));
        assertThrows(IllegalArgumentException.class, () -> ImmutableGrid.copyOf(2, 2, List.of(first, different)));
        assertThrows(IllegalArgumentException.class, () -> ImmutableGrid.copyOfDeriveCounts(List.of(first, first)));
        assertThrows(IllegalArgumentException.class, () -> ImmutableGrid.copyOfDeriveCounts(List.of(first, different)));
    }

    @Test
    public void test_copyOf_singleUseIterable() {
        List<Cell<String>> cells = List.of(ImmutableCell.of(1, 2, "first"), ImmutableCell.of(0, 0, "second"));
        Iterator<Cell<String>> firstIterator = cells.iterator();
        ImmutableGrid<String> explicit = ImmutableGrid.copyOf(3, 4, () -> firstIterator);
        assertEquals("first", explicit.get(1, 2));
        assertEquals("second", explicit.get(0, 0));

        Iterator<Cell<String>> secondIterator = cells.iterator();
        ImmutableGrid<String> derived = ImmutableGrid.copyOfDeriveCounts(() -> secondIterator);
        assertEquals(2, derived.rowCount());
        assertEquals(3, derived.columnCount());
        assertEquals("first", derived.get(1, 2));
        assertEquals("second", derived.get(0, 0));
    }

    @Test
    public void test_copyOfDeriveCounts_reusedIteratorCell() {
        DenseGrid<String> input = DenseGrid.create(2, 2);
        input.put(0, 0, "first");
        input.put(1, 1, "second");
        ImmutableGrid<String> test = ImmutableGrid.copyOfDeriveCounts(input.cells());
        assertEquals("first", test.get(0, 0));
        assertEquals("second", test.get(1, 1));
    }

    @Test
    public void test_copyOf_intIntCells_empty() {
        ImmutableGrid<String> test = ImmutableGrid.copyOf(2, 3, ImmutableList.<Cell<String>>of());
        assertEquals(2, test.rowCount());
        assertEquals(3, test.columnCount());
        checkGrid(test);
        assertEquals(true, test instanceof EmptyGrid);
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_intIntCells_negativeRowCount() {
        ImmutableGrid.copyOf(-2, 3, ImmutableList.of(new MockCell(0, 1, "World")));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_intIntCells_negativeColumnCount() {
        ImmutableGrid.copyOf(2, -3, ImmutableList.of(new MockCell(0, 1, "World")));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_intIntCells_negativeRow() {
        ImmutableGrid.copyOf(2, 2, ImmutableList.of(new MockCell(-1, 2, "Hello")));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_intIntCells_negativeColumn() {
        ImmutableGrid.copyOf(2, 2, ImmutableList.of(new MockCell(1, -2, "Hello")));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_intIntCells_rowEqualRowCount() {
        ImmutableGrid.copyOf(1, 1, ImmutableList.of(new MockCell(1, 0, "World")));
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOf_intIntCells_columnEqualColumnCount() {
        ImmutableGrid.copyOf(1, 1, ImmutableList.of(new MockCell(0, 1, "World")));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_intIntCells_nullValue() {
        ImmutableGrid.copyOf(2, 2, ImmutableList.of(new MockCell(0, 1, null)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOf_intIntCells_null() {
        ImmutableGrid.copyOf(2, 2, (Iterable<Cell<String>>) null);
    }

    //-----------------------------------------------------------------------
    @Test
    public void test_copyOfDeriveCounts_Cells_size0() {
        SparseGrid<String> hash = SparseGrid.create(2, 2);
        ImmutableGrid<String> test = ImmutableGrid.copyOfDeriveCounts(hash.cells());
        assertEquals(0, test.rowCount());
        assertEquals(0, test.columnCount());
        checkGrid(test);
        assertEquals(true, test instanceof EmptyGrid);
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOfDeriveCounts_null() {
        ImmutableGrid.copyOfDeriveCounts((Iterable<Cell<String>>) null);
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOfDeriveCounts_badGrid_negativeRow() {
        ImmutableSet<MockCell> set = ImmutableSet.of(new MockCell(-1, 2, "Hello"));
        ImmutableGrid.copyOfDeriveCounts(set);
    }

    @Test(expected = IndexOutOfBoundsException.class)
    public void test_copyOfDeriveCounts_badGrid_negativeColumn() {
        ImmutableSet<MockCell> set = ImmutableSet.of(new MockCell(1, -2, "Hello"));
        ImmutableGrid.copyOfDeriveCounts(set);
    }

    @Test(expected = IllegalArgumentException.class)
    public void test_copyOfDeriveCounts_badGrid_nullValue() {
        ImmutableSet<MockCell> set = ImmutableSet.of(new MockCell(1, 2, null));
        ImmutableGrid.copyOfDeriveCounts(set);
    }

    @Test
    public void test_copyOfDeriveCounts_maximumIndices() {
        IllegalArgumentException rowException = assertThrows(IllegalArgumentException.class,
                () -> ImmutableGrid.copyOfDeriveCounts(List.of(ImmutableCell.of(Integer.MAX_VALUE, 0, "value"))));
        assertEquals("Row count cannot be derived from row index: 2147483647", rowException.getMessage());
        IllegalArgumentException columnException = assertThrows(IllegalArgumentException.class,
                () -> ImmutableGrid.copyOfDeriveCounts(List.of(ImmutableCell.of(0, Integer.MAX_VALUE, "value"))));
        assertEquals("Column count cannot be derived from column index: 2147483647", columnException.getMessage());

        ImmutableGrid<String> grid = ImmutableGrid.copyOfDeriveCounts(
                List.of(ImmutableCell.of(Integer.MAX_VALUE - 1, Integer.MAX_VALUE - 1, "value")));
        assertEquals(Integer.MAX_VALUE, grid.rowCount());
        assertEquals(Integer.MAX_VALUE, grid.columnCount());
        assertEquals("value", grid.get(Integer.MAX_VALUE - 1, Integer.MAX_VALUE - 1));
        assertFalse(grid.isFull());
    }

}
