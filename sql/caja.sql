SET NAMES utf8mb4; -- las tildes se guardan bien aunque el cliente mysql use otra codificación
-- Módulo de caja de D'PAO Cookies: ventas por punto de venta y vendedora, con medio de pago
-- de una lista cerrada, y cierre diario (esperado vs. declarado por medio de pago).
-- Se aplica DESPUÉS de schema.sql (y de catalogo-dpao.sql si se usa el catálogo real).
-- No borra nada; se puede ejecutar más de una vez. Requiere MySQL 8.0.16+ (CHECK aplicados).

CREATE TABLE IF NOT EXISTS punto_venta (
 id_punto_venta INT PRIMARY KEY AUTO_INCREMENT,
 nombre VARCHAR(60) NOT NULL UNIQUE,
 activo BOOLEAN NOT NULL DEFAULT TRUE,
 CHECK (CHAR_LENGTH(TRIM(nombre)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS vendedora (
 id_vendedora INT PRIMARY KEY AUTO_INCREMENT,
 nombre VARCHAR(80) NOT NULL,
 id_punto_venta INT NOT NULL,
 activo BOOLEAN NOT NULL DEFAULT TRUE,
 UNIQUE KEY uq_vendedora_punto (nombre, id_punto_venta),
 FOREIGN KEY (id_punto_venta) REFERENCES punto_venta(id_punto_venta) ON DELETE RESTRICT,
 CHECK (CHAR_LENGTH(TRIM(nombre)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Cada venta descuenta el stock en el Kardex en la MISMA transacción (id_movimiento obligatorio).
CREATE TABLE IF NOT EXISTS venta (
 id_venta BIGINT PRIMARY KEY AUTO_INCREMENT,
 id_punto_venta INT NOT NULL,
 id_vendedora INT NOT NULL,
 id_producto INT NOT NULL,
 cantidad INT NOT NULL CHECK (cantidad > 0),
 precio_unitario DECIMAL(10,2) NOT NULL CHECK (precio_unitario >= 0),
 importe DECIMAL(10,2) NOT NULL,
 medio_pago ENUM('EFECTIVO','YAPE','PLIN','TRANSFERENCIA') NOT NULL,
 fecha DATE NOT NULL,
 fecha_registro TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 id_movimiento BIGINT NOT NULL UNIQUE,
 FOREIGN KEY (id_punto_venta) REFERENCES punto_venta(id_punto_venta) ON DELETE RESTRICT,
 FOREIGN KEY (id_vendedora) REFERENCES vendedora(id_vendedora) ON DELETE RESTRICT,
 FOREIGN KEY (id_producto) REFERENCES producto(id_producto) ON DELETE RESTRICT,
 FOREIGN KEY (id_movimiento) REFERENCES movimiento_kardex(id_movimiento) ON DELETE RESTRICT,
 CHECK (importe = cantidad * precio_unitario),
 INDEX idx_venta_caja (id_punto_venta, fecha, id_vendedora)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Un cierre por punto de venta, vendedora y día. Toda diferencia exige motivo y detalle.
CREATE TABLE IF NOT EXISTS cierre_caja (
 id_cierre BIGINT PRIMARY KEY AUTO_INCREMENT,
 id_punto_venta INT NOT NULL,
 id_vendedora INT NOT NULL,
 fecha DATE NOT NULL,
 total_esperado DECIMAL(10,2) NOT NULL CHECK (total_esperado >= 0),
 total_declarado DECIMAL(10,2) NOT NULL CHECK (total_declarado >= 0),
 diferencia DECIMAL(10,2) NOT NULL,
 motivo VARCHAR(60) NULL,
 detalle VARCHAR(255) NULL,
 fecha_registro TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uq_cierre (id_punto_venta, id_vendedora, fecha),
 FOREIGN KEY (id_punto_venta) REFERENCES punto_venta(id_punto_venta) ON DELETE RESTRICT,
 FOREIGN KEY (id_vendedora) REFERENCES vendedora(id_vendedora) ON DELETE RESTRICT,
 CHECK (diferencia = total_declarado - total_esperado),
 CHECK (diferencia = 0 OR (motivo IS NOT NULL AND CHAR_LENGTH(TRIM(detalle)) > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS cierre_detalle (
 id_cierre BIGINT NOT NULL,
 medio_pago ENUM('EFECTIVO','YAPE','PLIN','TRANSFERENCIA') NOT NULL,
 ventas INT NOT NULL CHECK (ventas >= 0),
 esperado DECIMAL(10,2) NOT NULL CHECK (esperado >= 0),
 declarado DECIMAL(10,2) NOT NULL CHECK (declarado >= 0),
 PRIMARY KEY (id_cierre, medio_pago),
 FOREIGN KEY (id_cierre) REFERENCES cierre_caja(id_cierre) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

START TRANSACTION;
-- Puntos de venta del dueño (los mismos que se eligen al ingresar).
INSERT IGNORE INTO punto_venta(nombre) VALUES ('Plaza Mayor'), ('Delivery');
-- Vendedoras de DEMOSTRACIÓN (nombres ficticios: no se usan datos de trabajadoras reales).
INSERT IGNORE INTO vendedora(nombre, id_punto_venta)
SELECT v.nombre, p.id_punto_venta FROM (
  SELECT 'Vendedora turno mañana' AS nombre, 'Plaza Mayor' AS punto
  UNION ALL SELECT 'Vendedora turno tarde', 'Plaza Mayor'
  UNION ALL SELECT 'Repartidor delivery', 'Delivery'
) v JOIN punto_venta p ON p.nombre = v.punto;
COMMIT;
