package pe.com.dpaocookies.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import pe.com.dpaocookies.dto.InsumoDTO;
import pe.com.dpaocookies.exception.AplicacionException;
import pe.com.dpaocookies.facade.InventarioFacade;
import pe.com.dpaocookies.util.ExcelInsumos;

/** Descarga el inventario de insumos como archivo de Excel (Apache POI). */
@WebServlet(name = "ExcelInsumosServlet", urlPatterns = {"/insumos/excel"})
public class ExcelInsumosServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        List<InsumoDTO> insumos;
        try {
            insumos = facade.listarInsumos();
        } catch (AplicacionException exception) {
            response.sendError(503, exception.getMessage());
            return;
        }
        String archivo = "insumos-" + LocalDate.now(InventarioFacade.ZONA) + ".xlsx";
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + archivo + "\"");
        ExcelInsumos.escribir(insumos, response.getOutputStream());
    }
}
