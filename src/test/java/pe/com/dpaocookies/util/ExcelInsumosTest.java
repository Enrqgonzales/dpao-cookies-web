package pe.com.dpaocookies.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import pe.com.dpaocookies.dto.InsumoDTO;

class ExcelInsumosTest {

    @Test
    void cadaInsumoQuedaEnUnaFilaConSusNumeros() throws IOException {
        InsumoDTO harina = new InsumoDTO();
        harina.setCodigo("INS-001");
        harina.setNombre("Harina de trigo");
        harina.setNombreCategoria("Insumos de cocina");
        harina.setUnidadMedida("kg");
        harina.setStockActual(new BigDecimal("4.50"));
        harina.setStockMinimo(new BigDecimal("10.00"));
        harina.setCostoUnitario(new BigDecimal("3.80"));
        harina.setBajoStock(true);

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ExcelInsumos.escribir(List.of(harina), salida);

        try (Workbook libro = new XSSFWorkbook(new ByteArrayInputStream(salida.toByteArray()))) {
            Sheet hoja = libro.getSheet("Insumos");
            assertEquals(2, hoja.getPhysicalNumberOfRows());
            assertEquals("Código", hoja.getRow(0).getCell(0).getStringCellValue());
            Row fila = hoja.getRow(1);
            assertEquals("Harina de trigo", fila.getCell(1).getStringCellValue());
            assertEquals(4.5, fila.getCell(4).getNumericCellValue());
            assertEquals("Reponer", fila.getCell(7).getStringCellValue());
        }
    }
}
