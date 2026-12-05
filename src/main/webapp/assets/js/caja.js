/* Pantalla de caja: ventas del día con la API REST y jQuery.
   GET  /api/caja?vendedora=N      → lista de ventas y cuadre
   POST /api/caja/ventas           → registra una venta (descuenta stock en el Kardex)
   PUT  /api/caja/ventas/{id}      → corrige el medio de pago
   Toda llamada lleva el token CSRF en la cabecera X-CSRF-Token; sin sesión la API responde 401.
   Después de cada cambio se pide a JSF (f:ajax) que recalcule el cuadre del cierre. */
(function ($) {
  'use strict';
  $(function () {
    const $app = $('#caja-app');
    if (!$app.length) return;
    const contexto = $app.data('contexto') || '';
    const api = contexto + '/api';
    $.ajaxSetup({ headers: { 'X-CSRF-Token': $('input[name="csrf"]').first().val() }, dataType: 'json' });
    $(document).ajaxError(function (evento, xhr) {
      if (xhr.status === 401) window.location.href = contexto + '/app/acceso.xhtml';
    });
    // Aviso flotante con el mismo estilo que los mensajes de JSF.
    const DPAO = {
      aviso: function (texto, error) {
        const $lista = $('<ul class="aviso-flotante"></ul>')
          .append($('<li></li>').addClass(error ? 'aviso-error' : 'aviso-ok').text(texto));
        $('[role="status"]').first().empty().append($lista);
        setTimeout(function () { $lista.prop('hidden', true); }, 6000);
      },
      mensajeError: function (xhr) {
        const r = xhr.responseJSON || {};
        return r.mensaje || r.error || 'No se pudo completar la operación. Inténtalo de nuevo.';
      }
    };
    const vendedora = Number($app.data('vendedora'));
    const cerrada = String($app.data('cerrada')) === 'true';
    const medios = [['EFECTIVO', 'Efectivo'], ['YAPE', 'Yape'], ['PLIN', 'Plin'], ['TRANSFERENCIA', 'Transferencia']];
    const $tbody = $('#ventas-cuerpo');

    function soles(valor) { return Number(valor).toFixed(2); }

    function pintar(caja) {
      $tbody.empty();
      $('#ventas-vacio').prop('hidden', caja.ventas.length > 0);
      $('#ventas-tabla').prop('hidden', caja.ventas.length === 0);
      $('#ventas-resumen').text(caja.ventas.length + ' ventas · ' + caja.unidades + ' galletas · S/ ' + soles(caja.totalEsperado));
      caja.ventas.forEach(function (v) {
        const $fila = $('<tr></tr>').attr('data-id', v.id);
        $('<td></td>').append($('<span class="t-fuerte"></span>').text(v.sabor))
          .append($('<span class="sub"></span>').text(v.hora + ' · ' + v.cantidad + ' × ' + soles(v.precioUnitario)))
          .appendTo($fila);
        $('<td class="num"></td>').text(soles(v.importe)).appendTo($fila);
        const $celda = $('<td class="text-end"></td>');
        if (cerrada) {
          $celda.text(v.medioEtiqueta);
        } else {
          const $select = $('<select class="form-select form-select-sm medio-venta"></select>')
            .attr('aria-label', 'Medio de pago de ' + v.sabor);
          medios.forEach(function (m) { $('<option></option>').val(m[0]).text(m[1]).prop('selected', m[0] === v.medioPago).appendTo($select); });
          $celda.append($select);
        }
        $fila.append($celda).appendTo($tbody);
      });
    }

    function cargar() {
      return $.getJSON(api + '/caja', { vendedora: vendedora }).done(pintar)
        .fail(function (xhr) { DPAO.aviso(DPAO.mensajeError(xhr), true); });
    }

    // Tras vender, el stock de vitrina del sabor baja en la lista sin recargar la página.
    function actualizarSabor(idProducto, cantidad) {
      const $op = $('#venta-sabor option[value="' + idProducto + '"]');
      const stock = Number($op.data('stock')) - cantidad;
      $op.data('stock', stock)
        .text($op.data('nombre') + ' · S/ ' + soles($op.data('precio')) + ' · ' + stock + ' en vitrina')
        .prop('disabled', stock <= 0);
    }

    // Botón oculto de JSF con f:ajax: recalcula el cuadre del cierre en el servidor.
    function refrescarCierre() {
      const boton = document.getElementById('cierre:refrescar');
      if (boton) boton.click();
    }

    $('#form-venta').on('submit', function (e) {
      e.preventDefault();
      const $error = $('#venta-error').prop('hidden', true);
      const cantidad = Number($('#venta-cantidad').val());
      if (!Number.isInteger(cantidad) || cantidad < 1) {
        $error.text('Escribe cuántas galletas en números enteros: 1, 2, 3…').prop('hidden', false);
        $('#venta-cantidad').trigger('focus');
        return;
      }
      const $boton = $(this).find('button[type="submit"]').prop('disabled', true);
      $.ajax({
        url: api + '/caja/ventas',
        method: 'POST',
        contentType: 'application/json',
        data: JSON.stringify({
          idVendedora: vendedora,
          idProducto: Number($('#venta-sabor').val()) || 0,
          cantidad: cantidad,
          medioPago: $('input[name="venta-medio"]:checked').val() || ''
        })
      }).done(function (v) {
        DPAO.aviso('Venta registrada · ' + v.cantidad + ' ' + v.sabor + ' · S/ ' + soles(v.importe) + ' · ' + v.medioEtiqueta);
        $('#venta-cantidad').val(1);
        cargar();
        actualizarSabor($('#venta-sabor').val(), v.cantidad);
        refrescarCierre();
      }).fail(function (xhr) {
        const mensaje = DPAO.mensajeError(xhr);
        $error.text(mensaje).prop('hidden', false);
        // Otra pestaña o equipo ya cerró esta caja: se recarga para mostrarla cerrada.
        if (/ya está cerrada|ya fue cerrada/.test(mensaje)) setTimeout(function () { location.reload(); }, 2500);
      }).always(function () { $boton.prop('disabled', false); });
    });

    $tbody.on('change', 'select.medio-venta', function () {
      const $select = $(this);
      const id = $select.closest('tr').data('id');
      $.ajax({
        url: api + '/caja/ventas/' + id,
        method: 'PUT',
        contentType: 'application/json',
        data: JSON.stringify({ medioPago: $select.val() })
      }).done(function (v) {
        DPAO.aviso('Medio corregido · ' + v.sabor + ' ahora es ' + v.medioEtiqueta);
        refrescarCierre();
      }).fail(function (xhr) {
        DPAO.aviso(DPAO.mensajeError(xhr), true);
        cargar();
      });
    });

    $('#vendedora').on('change', function () { this.form.submit(); });

    // Confirmación del cierre: el panel se vuelve a dibujar con f:ajax, por eso se escucha en el documento.
    // Si al pedir el cierre se recalcula el cuadre (el monto recién escrito dispara f:ajax), el resumen se vuelve
    // a mostrar ya con las cifras nuevas.
    let confirmando = false;
    function mostrarConfirmacion(enfocar) {
      const $panel = $(document.getElementById('cierre:confirmar'));
      $panel.prop('hidden', false);
      $('#pedir-cierre').prop('hidden', true);
      if (enfocar) $panel.find('input[type="submit"]').trigger('focus');
    }
    $(document).on('click', '#pedir-cierre', function () {
      confirmando = true;
      mostrarConfirmacion(true);
    }).on('click', '#volver-cierre', function () {
      confirmando = false;
      $(document.getElementById('cierre:confirmar')).prop('hidden', true);
      $('#pedir-cierre').prop('hidden', false).trigger('focus');
    });
    if (window.jsf && jsf.ajax) {
      jsf.ajax.addOnEvent(function (datos) {
        if (datos.status === 'success' && confirmando) mostrarConfirmacion(false);
      });
    }

    cargar();
  });
})(window.jQuery);
