package pe.com.dpaocookies.util;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import pe.com.dpaocookies.dto.InsumoDTO;

/** Arma con Apache POI la hoja de Excel (.xlsx) del inventario de insumos. */
public final class ExcelInsumos {

    static final String[] COLUMNAS = {"Código", "Insumo", "Categoría", "Unidad", "Stock", "Mínimo",
        "Costo unitario (S/)", "Estado"};
    private static final int[] ANCHOS = {12, 30, 22, 10, 12, 12, 18, 12};

    private ExcelInsumos() {
        // Clase utilitaria.
    }

    public static void escribir(List<InsumoDTO> insumos, OutputStream salida) throws IOException {
        // Guava: valida los argumentos con un mensaje claro.
        Preconditions.checkNotNull(insumos, "Falta la lista de insumos.");
        Preconditions.checkNotNull(salida, "Falta el destino del archivo.");
        try (Workbook libro = new XSSFWorkbook()) {
            Sheet hoja = libro.createSheet("Insumos");

            Font negrita = libro.createFont();
            negrita.setBold(true);
            CellStyle encabezado = libro.createCellStyle();
            encabezado.setFont(negrita);
            CellStyle numero = libro.createCellStyle();
            numero.setDataFormat(libro.createDataFormat().getFormat("#,##0.00"));

            Row fila = hoja.createRow(0);
            for (int i = 0; i < COLUMNAS.length; i++) {
                Cell celda = fila.createCell(i);
                celda.setCellValue(COLUMNAS[i]);
                celda.setCellStyle(encabezado);
                hoja.setColumnWidth(i, ANCHOS[i] * 256);
            }

            int numeroFila = 1;
            for (InsumoDTO insumo : insumos) {
                fila = hoja.createRow(numeroFila++);
                fila.createCell(0).setCellValue(insumo.getCodigo());
                fila.createCell(1).setCellValue(insumo.getNombre());
                fila.createCell(2).setCellValue(insumo.getNombreCategoria());
                fila.createCell(3).setCellValue(insumo.getUnidadMedida());
                numero(fila, 4, insumo.getStockActual().doubleValue(), numero);
                numero(fila, 5, insumo.getStockMinimo().doubleValue(), numero);
                numero(fila, 6, insumo.getCostoUnitario().doubleValue(), numero);
                fila.createCell(7).setCellValue(insumo.isBajoStock() ? "Reponer" : "OK");
            }
            // La fila de títulos queda fija al bajar por la hoja.
            hoja.createFreezePane(0, 1);
            libro.write(salida);
        }
    }

    private static void numero(Row fila, int columna, double valor, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        celda.setCellValue(valor);
        celda.setCellStyle(estilo);
    }
}
