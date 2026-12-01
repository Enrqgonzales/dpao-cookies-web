/* D'PAO COOKIES — Insumos con jQuery (Ajax) y la API REST /api/insumos.
   - Nuevo insumo: POST en JSON; los errores salen junto a cada campo, sin recargar.
   - Ajuste por conteo: PUT en JSON y luego GET de la lista para actualizar la fila.
   El token CSRF viaja en la cabecera X-CSRF-Token. Si JavaScript no está disponible,
   los formularios JSF siguen funcionando como siempre. */
$(function () {
  'use strict';

  var CLAVE_AVISO = 'dpao-aviso-insumos';

  /** Muestra un aviso flotante con el mismo estilo que los mensajes de JSF. */
  function aviso(texto, clase) {
    var $lista = $('<ul class="aviso-flotante"></ul>').append($('<li></li>').addClass(clase).text(texto));
    $('[role="status"]').first().empty().append($lista);
    setTimeout(function () { $lista.prop('hidden', true); }, 8000);
  }

  /** "2.5" → 2.5; vacío o texto → null (el servidor responde con el mensaje del campo). */
  function numero(valor) {
    var texto = $.trim(valor || '');
    return /^\d+(\.\d+)?$/.test(texto) ? parseFloat(texto) : null;
  }

  /** 1541.5 → "1,541.50" (igual que Formato.monto en el servidor). */
  function monto(valor) {
    return Number(valor).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  }

  function limpiarErrores($form) {
    $form.find('.error-js').remove();
    $form.find('.is-invalid').removeClass('is-invalid').attr('aria-invalid', 'false');
  }

  /** Pone cada mensaje de la API bajo su campo; si no hay campo, lo muestra como aviso. */
  function mostrarErrores($form, xhr, campos) {
    var respuesta = xhr.responseJSON || {};
    var ubicados = 0;
    $.each(respuesta.errores || {}, function (clave, mensaje) {
      var campo = document.getElementById($form.attr('id') + ':' + (campos[clave] || clave));
      if (campo) {
        $(campo).addClass('is-invalid').attr('aria-invalid', 'true')
          .after($('<span class="error-campo error-js"></span>').text(mensaje));
        ubicados++;
      }
    });
    if (ubicados === 0) {
      aviso(respuesta.mensaje || 'No se pudo completar la operación. Intenta nuevamente.', 'aviso-error');
    }
    $form.find('[aria-invalid="true"]').first().trigger('focus');
  }

  function enviar($form, metodo, url, datos) {
    return $.ajax({
      url: url,
      method: metodo,
      contentType: 'application/json; charset=UTF-8',
      dataType: 'json',
      headers: { 'X-CSRF-Token': $form.find('input[name="csrf"]').val() },
      data: JSON.stringify(datos)
    });
  }

  // Aviso que dejó un registro antes de recargar la página.
  try {
    var pendiente = sessionStorage.getItem(CLAVE_AVISO);
    if (pendiente) { sessionStorage.removeItem(CLAVE_AVISO); aviso(pendiente, 'aviso-ok'); }
  } catch (e) { /* sin almacenamiento */ }

  // ------------------------------------------------------------ POST: nuevo insumo
  $('#formulario[data-api]').on('submit', function (evento) {
    evento.preventDefault();
    var $form = $(this);
    var id = function (campo) { return document.getElementById('formulario:' + campo); };
    limpiarErrores($form);
    enviar($form, 'POST', $form.data('api'), {
      codigo: $(id('codigo')).val(),
      nombre: $(id('nombre')).val(),
      unidadMedida: $(id('unidad')).val(),
      idCategoria: parseInt($(id('categoria')).val(), 10) || 0,
      stockActual: numero($(id('stock')).val()),
      stockMinimo: numero($(id('minimo')).val()),
      costoUnitario: numero($(id('costo')).val())
    }).done(function (respuesta) {
      try { sessionStorage.setItem(CLAVE_AVISO, respuesta.mensaje); } catch (e) { /* sin almacenamiento */ }
      window.location.href = $form.data('volver');   // la tabla se vuelve a armar con el insumo nuevo
    }).fail(function (xhr) {
      mostrarErrores($form, xhr, {});
    });
  });

  // ------------------------------------------------- PUT + GET: ajuste por conteo
  $('#ajuste[data-api]').on('submit', function (evento) {
    evento.preventDefault();
    var $form = $(this);
    var idInsumo = $form.data('id');
    limpiarErrores($form);
    enviar($form, 'PUT', $form.data('api') + '/' + idInsumo, {
      stockContado: numero($(document.getElementById('ajuste:contado')).val())
    }).done(function (respuesta) {
      // GET: lee la lista actualizada y cambia solo la fila del insumo ajustado.
      $.getJSON($form.data('api')).done(function (insumos) {
        $.each(insumos, function (i, insumo) {
          if (insumo.idInsumo !== idInsumo) return;
          $('[data-stock="' + idInsumo + '"]').text(monto(insumo.stockActual));
          $('[data-reponer="' + idInsumo + '"]').toggleClass('d-none', !insumo.bajoStock);
        });
        // La cápsula de la cabecera («N por atender») también cambia con el ajuste.
        $('.capsula').load($form.data('volver') + ' .capsula > *');
      });
      $form.closest('.velo-hoja').remove();
      history.replaceState(null, '', $form.data('volver'));
      aviso(respuesta.mensaje, 'aviso-ok');
    }).fail(function (xhr) {
      mostrarErrores($form, xhr, { cantidad: 'contado', item: 'contado' });
    });
  });
});
