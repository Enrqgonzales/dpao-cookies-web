<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%-- Página propia para 403, 404 y 500: las rutas salen del contexto real (local o raíz en Railway). --%>
<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Algo sali&oacute; mal | D'PAO COOKIES</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/vendor/bootstrap/bootstrap.min.css">
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/dpao.css?v=4">
</head>
<body>
<main class="acceso">
  <div class="tarjeta">
    <div class="lado-marca"><img src="${pageContext.request.contextPath}/assets/img/chef-galleta.png" alt=""></div>
    <div class="d-flex flex-column gap-3 p-4 justify-content-center">
      <h1>Algo sali&oacute; mal</h1>
      <p>La p&aacute;gina no existe o no se pudo completar la operaci&oacute;n. Vuelve al inicio e int&eacute;ntalo de nuevo.</p>
      <a class="btn-principal" href="${pageContext.request.contextPath}/">Volver al inicio</a>
    </div>
  </div>
</main>
</body>
</html>
