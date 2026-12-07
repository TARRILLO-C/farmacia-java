-- =============================================================================
-- Base de datos del Sistema de Gestión de Farmacia (FarmaciaLink / SGF)
-- Esquema completo (generado desde las entidades JPA del backend) + datos de ejemplo:
-- roles, usuarios (admin/admin123, farmaceutico/farma123, cajero/cajero123, tarrillo),
-- catálogos, productos con lotes, clientes, proveedores, una compra y una venta.
--
-- Uso:
--   * Docker: se carga solo en el primer arranque (docker compose up -d --build).
--   * XAMPP / MySQL local: mysql -u root -p < farmacia_bd.sql
-- ¡ATENCIÓN! Borra y vuelve a crear farmacia_db: no ejecutar sobre datos reales.
-- =============================================================================
DROP DATABASE IF EXISTS farmacia_db;
CREATE DATABASE farmacia_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE farmacia_db;


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
DROP TABLE IF EXISTS `cajas`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cajas` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `diferencia` double DEFAULT NULL,
  `estado` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha_apertura` datetime(6) NOT NULL,
  `fecha_cierre` datetime(6) DEFAULT NULL,
  `monto_cierre` double DEFAULT NULL,
  `monto_inicial` double NOT NULL,
  `observaciones_apertura` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `observaciones_cierre` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `saldo_esperado_efectivo` double DEFAULT NULL,
  `total_egresos_manuales` double DEFAULT NULL,
  `total_ingresos_manuales` double DEFAULT NULL,
  `total_ventas_digital` double DEFAULT NULL,
  `total_ventas_efectivo` double DEFAULT NULL,
  `total_ventas_tarjeta` double DEFAULT NULL,
  `usuario_apertura_id` bigint NOT NULL,
  `usuario_cierre_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_caja_estado` (`estado`),
  KEY `idx_caja_fecha_apertura` (`fecha_apertura`),
  KEY `FK2tinyxfax3d2rlsyrvxar4dou` (`usuario_apertura_id`),
  KEY `FKl2co53lerjxlmuu3m5v12q8ne` (`usuario_cierre_id`),
  CONSTRAINT `FK2tinyxfax3d2rlsyrvxar4dou` FOREIGN KEY (`usuario_apertura_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `FKl2co53lerjxlmuu3m5v12q8ne` FOREIGN KEY (`usuario_cierre_id`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `cajas` WRITE;
/*!40000 ALTER TABLE `cajas` DISABLE KEYS */;
/*!40000 ALTER TABLE `cajas` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `categorias`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `categorias` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `descripcion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nombre` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKqcog8b7hps1hioi9onqwjdt6y` (`nombre`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `categorias` WRITE;
/*!40000 ALTER TABLE `categorias` DISABLE KEYS */;
INSERT INTO `categorias` (`id`, `activo`, `created_at`, `descripcion`, `nombre`, `updated_at`) VALUES (1,0x01,'2026-12-06 19:08:58.208520','Medicamentos para el alivio del dolor y fiebre','Analgésicos y Antipiréticos','2026-12-06 19:08:58.208551'),(2,0x01,'2026-12-06 19:08:58.208571','Fármacos bajo estricta prescripción médica','Antibióticos y Antimicrobianos','2026-12-06 19:08:58.208575'),(3,0x01,'2026-12-06 19:08:58.208583','Medicamentos no esteroideos (AINEs)','Antiinflamatorios','2026-12-06 19:08:58.208587'),(4,0x01,'2026-12-06 19:08:58.208598','Tratamiento de reacciones alérgicas','Antihistamínicos','2026-12-06 19:08:58.208601'),(5,0x01,'2026-12-06 19:08:58.208607','Antiácidos y protectores gástricos','Gastrointestinales','2026-12-06 19:08:58.208610'),(6,0x01,'2026-12-06 19:08:58.208618','Complejos nutricionales y multivitamínicos','Vitaminas y Suplementos','2026-12-06 19:08:58.208622');
/*!40000 ALTER TABLE `categorias` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `clientes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `clientes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `direccion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `email` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nombre_completo` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `numero_documento` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `telefono` varchar(25) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tipo_documento` varchar(15) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_cliente_numero_documento` (`numero_documento`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `clientes` WRITE;
/*!40000 ALTER TABLE `clientes` DISABLE KEYS */;
INSERT INTO `clientes` (`id`, `activo`, `created_at`, `direccion`, `email`, `nombre_completo`, `numero_documento`, `telefono`, `tipo_documento`, `updated_at`) VALUES (1,0x01,'2026-12-06 19:08:59.121882','Av. José Pardo 450, Miraflores','cmorales@gmail.com','Carlos Morales Mendoza','45678912','987654321','DNI','2026-12-06 19:08:59.121914'),(2,0x01,'2026-12-06 19:08:59.138022','Jr. Los Sauces 280, San Isidro','valeria.bendezu@gmail.com','Valeria Bendezú Huamán','71234567','976543210','DNI','2026-12-06 19:08:59.138045'),(3,0x01,'2026-12-06 19:08:59.150340','Calle Las Flores 112, Lince','jorge.quispe@outlook.com','Jorge Luis Quispe','10456789','965432109','DNI','2026-12-06 19:08:59.150373'),(4,0x01,'2026-12-06 19:08:59.154678','Av. Javier Prado Este 2450, San Borja','adquisiciones@saludintegral.pe','Clínica Salud Integral S.A.C.','20601234567','014228990','RUC','2026-12-06 19:08:59.154701');
/*!40000 ALTER TABLE `clientes` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `compras`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `compras` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `estado` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha_compra` datetime(6) NOT NULL,
  `numero_factura` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `total` double NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `proveedor_id` bigint NOT NULL,
  `usuario_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_compra_proveedor` (`proveedor_id`),
  KEY `idx_compra_usuario` (`usuario_id`),
  KEY `idx_compra_fecha` (`fecha_compra`),
  CONSTRAINT `FK4lnkw9964v2gf3b2sjbaealqw` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `FKabfd3b61ss0f7ebhao6evn5ec` FOREIGN KEY (`proveedor_id`) REFERENCES `proveedores` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `compras` WRITE;
/*!40000 ALTER TABLE `compras` DISABLE KEYS */;
INSERT INTO `compras` (`id`, `created_at`, `estado`, `fecha_compra`, `numero_factura`, `total`, `updated_at`, `proveedor_id`, `usuario_id`) VALUES (1,'2026-12-06 19:08:59.499416','COMPLETADA','2026-11-26 19:08:59.499350','FAC-2026-00452',120,'2026-12-06 19:08:59.499426',1,1);
/*!40000 ALTER TABLE `compras` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `detalle_compras`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `detalle_compras` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad` int NOT NULL,
  `fecha_vencimiento` date NOT NULL,
  `lote_asignado` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `precio_unitario` double NOT NULL,
  `subtotal` double NOT NULL,
  `compra_id` bigint NOT NULL,
  `producto_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_detalle_compra` (`compra_id`),
  KEY `idx_detalle_compra_producto` (`producto_id`),
  CONSTRAINT `FKobinn960qd4nxk1b3b0n6aps1` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`),
  CONSTRAINT `FKs7ksdchwhuo5bv58t28iti0f0` FOREIGN KEY (`compra_id`) REFERENCES `compras` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `detalle_compras` WRITE;
/*!40000 ALTER TABLE `detalle_compras` DISABLE KEYS */;
INSERT INTO `detalle_compras` (`id`, `cantidad`, `fecha_vencimiento`, `lote_asignado`, `precio_unitario`, `subtotal`, `compra_id`, `producto_id`) VALUES (1,1000,'2028-06-06','LOT-2026-A1',0.12,120,1,1);
/*!40000 ALTER TABLE `detalle_compras` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `detalle_ventas`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `detalle_ventas` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cantidad` int NOT NULL,
  `descuento` double NOT NULL,
  `precio_unitario` double NOT NULL,
  `subtotal` double NOT NULL,
  `lote_id` bigint NOT NULL,
  `venta_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_detalle_venta` (`venta_id`),
  KEY `idx_detalle_lote` (`lote_id`),
  CONSTRAINT `FK2dn1sdhrbmva44wbs9fy6l7mn` FOREIGN KEY (`venta_id`) REFERENCES `ventas` (`id`),
  CONSTRAINT `FKosir36nt7ao9a8vjv9u3frxa6` FOREIGN KEY (`lote_id`) REFERENCES `lotes_inventario` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `detalle_ventas` WRITE;
/*!40000 ALTER TABLE `detalle_ventas` DISABLE KEYS */;
INSERT INTO `detalle_ventas` (`id`, `cantidad`, `descuento`, `precio_unitario`, `subtotal`, `lote_id`, `venta_id`) VALUES (1,4,0.2,0.5,2,1,1);
/*!40000 ALTER TABLE `detalle_ventas` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `empleados`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `empleados` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `apellidos` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `dni` varchar(8) COLLATE utf8mb4_unicode_ci NOT NULL,
  `nombres` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `telefono` varchar(25) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_empleado_dni` (`dni`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `empleados` WRITE;
/*!40000 ALTER TABLE `empleados` DISABLE KEYS */;
INSERT INTO `empleados` (`id`, `activo`, `apellidos`, `created_at`, `dni`, `nombres`, `telefono`, `updated_at`) VALUES (1,0x01,'Pérez Administrador','2026-12-06 19:08:58.407047','70000001','Juan','987654321','2026-12-06 19:08:58.407089'),(2,0x01,'Tarrillo Condor','2026-12-06 19:08:58.620880','70000005','Nigson Shrimi','987654325','2026-12-06 19:08:58.620908'),(3,0x01,'López Farmacéutica','2026-12-06 19:08:58.794256','70000002','María','987654322','2026-12-06 19:08:58.794290'),(4,0x01,'Gómez Cajero','2026-12-06 19:08:58.948905','70000003','Pedro','987654323','2026-12-06 19:08:58.948931');
/*!40000 ALTER TABLE `empleados` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `fidelizacion_crm`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fidelizacion_crm` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `codigo_afiliado` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `estado_membresia` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha_afiliacion` date NOT NULL,
  `porcentaje_descuento` double DEFAULT NULL,
  `puntos_acumulados` int DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `cliente_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_fidelizacion_cliente` (`cliente_id`),
  UNIQUE KEY `idx_fidelizacion_codigo` (`codigo_afiliado`),
  CONSTRAINT `FK4t2aburcpyky59m0ft50xfu85` FOREIGN KEY (`cliente_id`) REFERENCES `clientes` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `fidelizacion_crm` WRITE;
/*!40000 ALTER TABLE `fidelizacion_crm` DISABLE KEYS */;
INSERT INTO `fidelizacion_crm` (`id`, `codigo_afiliado`, `created_at`, `estado_membresia`, `fecha_afiliacion`, `porcentaje_descuento`, `puntos_acumulados`, `updated_at`, `cliente_id`) VALUES (1,'CA-10025','2026-12-06 19:08:59.130687','ACTIVO','2026-06-06',10,140,'2026-12-06 19:08:59.130702',1),(2,'CA-10026','2026-12-06 19:08:59.143761','ACTIVO','2026-08-06',10,85,'2026-12-06 19:08:59.143768',2),(3,'CA-90001','2026-12-06 19:08:59.161047','ACTIVO','2026-02-06',15,420,'2026-12-06 19:08:59.161068',4);
/*!40000 ALTER TABLE `fidelizacion_crm` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `laboratorios`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `laboratorios` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `nombre` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `pais_origen` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKa9xwubi6lhgs5if65yiu1q6fj` (`nombre`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `laboratorios` WRITE;
/*!40000 ALTER TABLE `laboratorios` DISABLE KEYS */;
INSERT INTO `laboratorios` (`id`, `activo`, `created_at`, `nombre`, `pais_origen`) VALUES (1,0x01,'2026-12-06 19:08:58.275517','Genfar','Colombia'),(2,0x01,'2026-12-06 19:08:58.275543','Medifarma','Perú'),(3,0x01,'2026-12-06 19:08:58.275552','Bayer','Alemania'),(4,0x01,'2026-12-06 19:08:58.275559','Portugal','Perú'),(5,0x01,'2026-12-06 19:08:58.275567','Bagó','Argentina');
/*!40000 ALTER TABLE `laboratorios` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `lotes_inventario`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `lotes_inventario` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `codigo_lote` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `fecha_vencimiento` date NOT NULL,
  `precio_compra` double NOT NULL,
  `stock_actual` int NOT NULL,
  `stock_minimo` int NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `producto_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_producto_lote` (`producto_id`,`codigo_lote`),
  KEY `idx_lote_producto` (`producto_id`),
  KEY `idx_lote_vencimiento` (`fecha_vencimiento`),
  CONSTRAINT `FKne0bj9hhcho31q0fgxkvk8plq` FOREIGN KEY (`producto_id`) REFERENCES `productos` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `lotes_inventario` WRITE;
/*!40000 ALTER TABLE `lotes_inventario` DISABLE KEYS */;
INSERT INTO `lotes_inventario` (`id`, `activo`, `codigo_lote`, `created_at`, `fecha_vencimiento`, `precio_compra`, `stock_actual`, `stock_minimo`, `updated_at`, `producto_id`) VALUES (1,0x01,'LOT-2026-A1','2026-12-06 19:08:59.385388','2028-06-06',0.12,180,25,'2026-12-06 19:08:59.385403',1),(2,0x01,'LOT-2026-B4','2026-12-06 19:08:59.397370','2028-02-06',18.5,45,15,'2026-12-06 19:08:59.397380',2),(3,0x01,'LOT-2026-C2','2026-12-06 19:08:59.407959','2028-12-06',0.35,120,20,'2026-12-06 19:08:59.407974',3),(4,0x01,'LOT-2026-D8','2026-12-06 19:08:59.416140','2028-08-06',4.2,80,15,'2026-12-06 19:08:59.416149',4),(5,0x01,'LOT-2026-E5','2026-12-06 19:08:59.426523','2028-04-06',3.8,95,20,'2026-12-06 19:08:59.426536',5);
/*!40000 ALTER TABLE `lotes_inventario` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `metodos_pago`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `metodos_pago` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `descripcion` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nombre` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKd69ifwea3k50xlwa2lgghqtia` (`nombre`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `metodos_pago` WRITE;
/*!40000 ALTER TABLE `metodos_pago` DISABLE KEYS */;
INSERT INTO `metodos_pago` (`id`, `activo`, `descripcion`, `nombre`) VALUES (1,0x01,NULL,'Efectivo'),(2,0x01,NULL,'Tarjeta de Crédito/Débito'),(3,0x01,NULL,'Yape'),(4,0x01,NULL,'Plin'),(5,0x01,NULL,'Transferencia bancaria');
/*!40000 ALTER TABLE `metodos_pago` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `movimientos_caja`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `movimientos_caja` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `concepto` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha` datetime(6) NOT NULL,
  `metodo_pago` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `monto` double NOT NULL,
  `referencia_id` bigint DEFAULT NULL,
  `tipo` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `caja_id` bigint NOT NULL,
  `usuario_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_mov_caja_id` (`caja_id`),
  KEY `idx_mov_fecha` (`fecha`),
  KEY `FKs5nbchxrylhj695yi5ucqfbsk` (`usuario_id`),
  CONSTRAINT `FKaeoxelmltaoe716nyix1y4m07` FOREIGN KEY (`caja_id`) REFERENCES `cajas` (`id`),
  CONSTRAINT `FKs5nbchxrylhj695yi5ucqfbsk` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `movimientos_caja` WRITE;
/*!40000 ALTER TABLE `movimientos_caja` DISABLE KEYS */;
/*!40000 ALTER TABLE `movimientos_caja` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `presentaciones`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `presentaciones` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `nombre` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK1fur3c5fsjc6tex7fq5hm6iac` (`nombre`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `presentaciones` WRITE;
/*!40000 ALTER TABLE `presentaciones` DISABLE KEYS */;
INSERT INTO `presentaciones` (`id`, `created_at`, `nombre`) VALUES (1,'2026-12-06 19:08:58.253304','Tableta'),(2,'2026-12-06 19:08:58.253332','Jarabe'),(3,'2026-12-06 19:08:58.253339','Ampolla'),(4,'2026-12-06 19:08:58.253345','Cápsula Blanda');
/*!40000 ALTER TABLE `presentaciones` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `principios_activos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `principios_activos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `descripcion` text COLLATE utf8mb4_unicode_ci,
  `nombre` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKbad6vigodqx62coq7bp54u4ia` (`nombre`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `principios_activos` WRITE;
/*!40000 ALTER TABLE `principios_activos` DISABLE KEYS */;
INSERT INTO `principios_activos` (`id`, `created_at`, `descripcion`, `nombre`) VALUES (1,'2026-12-06 19:08:58.306254','Analgésico y antipirético','Paracetamol'),(2,'2026-12-06 19:08:58.306311','Antibiótico betalactámico','Amoxicilina / Ácido Clavulánico'),(3,'2026-12-06 19:08:58.306324','Antiinflamatorio no esteroideo','Ibuprofeno'),(4,'2026-12-06 19:08:58.306427','Antihistamínico H1 no sedante','Loratadina'),(5,'2026-12-06 19:08:58.306451','Inhibidor de bomba de protones','Omeprazol');
/*!40000 ALTER TABLE `principios_activos` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `productos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `productos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `codigo` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `descripcion` text COLLATE utf8mb4_unicode_ci,
  `nombre` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `precio_base_venta` double NOT NULL,
  `requiere_receta` bit(1) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `categoria_id` bigint NOT NULL,
  `laboratorio_id` bigint DEFAULT NULL,
  `presentacion_id` bigint DEFAULT NULL,
  `principio_activo_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_producto_codigo` (`codigo`),
  KEY `idx_producto_nombre` (`nombre`),
  KEY `idx_producto_categoria` (`categoria_id`),
  KEY `FKjsfnjfkp0ioi3qh26dtarh4w9` (`laboratorio_id`),
  KEY `FKihwvq6reyxa9bji2wpfgh3bvo` (`presentacion_id`),
  KEY `FKetynrto7vcres9ly9j2bexnl4` (`principio_activo_id`),
  CONSTRAINT `FK2fwq10nwymfv7fumctxt9vpgb` FOREIGN KEY (`categoria_id`) REFERENCES `categorias` (`id`),
  CONSTRAINT `FKetynrto7vcres9ly9j2bexnl4` FOREIGN KEY (`principio_activo_id`) REFERENCES `principios_activos` (`id`),
  CONSTRAINT `FKihwvq6reyxa9bji2wpfgh3bvo` FOREIGN KEY (`presentacion_id`) REFERENCES `presentaciones` (`id`),
  CONSTRAINT `FKjsfnjfkp0ioi3qh26dtarh4w9` FOREIGN KEY (`laboratorio_id`) REFERENCES `laboratorios` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `productos` WRITE;
/*!40000 ALTER TABLE `productos` DISABLE KEYS */;
INSERT INTO `productos` (`id`, `activo`, `codigo`, `created_at`, `descripcion`, `nombre`, `precio_base_venta`, `requiere_receta`, `updated_at`, `categoria_id`, `laboratorio_id`, `presentacion_id`, `principio_activo_id`) VALUES (1,0x01,'7750123456781','2026-12-06 19:08:59.357648','Caja con 100 tabletas para dolor y fiebre','Paracetamol 500mg Forte',0.5,0x00,'2026-12-06 19:08:59.357767',1,1,1,1),(2,0x01,'7750123456782','2026-12-06 19:08:59.392373','Tratamiento de infecciones respiratorias','Amoxicilina + Clavulánico 500/125mg',32,0x01,'2026-12-06 19:08:59.392399',2,2,1,2),(3,0x01,'7750123456783','2026-12-06 19:08:59.403250','Cápsulas blandas de rápida absorción','Ibuprofeno 400mg Cápsulas',1.2,0x00,'2026-12-06 19:08:59.403274',3,3,4,3),(4,0x01,'7750123456784','2026-12-06 19:08:59.411552','Antialérgico no sedante para rinitis','Loratadina 10mg',9.5,0x00,'2026-12-06 19:08:59.411568',4,4,1,4),(5,0x01,'7750123456785','2026-12-06 19:08:59.420608','Protector de mucosa gástrica y antiácido','Omeprazol 20mg Cápsulas',8.5,0x00,'2026-12-06 19:08:59.420658',5,1,4,5);
/*!40000 ALTER TABLE `productos` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `proveedores`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `proveedores` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `contacto` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `email` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `razon_social` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `ruc` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `telefono` varchar(25) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_proveedor_ruc` (`ruc`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `proveedores` WRITE;
/*!40000 ALTER TABLE `proveedores` DISABLE KEYS */;
INSERT INTO `proveedores` (`id`, `activo`, `contacto`, `created_at`, `email`, `razon_social`, `ruc`, `telefono`, `updated_at`) VALUES (1,0x01,'Ing. Roberto Silva','2026-12-06 19:08:59.102591','ventas@continental.com.pe','Droguería y Distribuidora Continental S.A.C.','20100123453','014332211','2026-12-06 19:08:59.102610'),(2,0x01,'Lic. Lucía Torres','2026-12-06 19:08:59.102626','contacto@panamericana.pe','Farmacéutica Panamericana S.A.','20501234568','015443322','2026-12-06 19:08:59.102630');
/*!40000 ALTER TABLE `proveedores` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `recibos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `recibos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cliente_direccion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `cliente_documento` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `cliente_nombre` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `correlativo` varchar(15) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `fecha_emision` datetime(6) NOT NULL,
  `metodo_pago` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `monto_descuento` double NOT NULL,
  `monto_impuesto` double NOT NULL,
  `monto_subtotal` double NOT NULL,
  `monto_total` double NOT NULL,
  `numero_recibo` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `serie` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tipo_comprobante` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `venta_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_recibo_numero` (`numero_recibo`),
  UNIQUE KEY `idx_recibo_venta` (`venta_id`),
  CONSTRAINT `FKgga8u233j20cb2cgj3vhwqngi` FOREIGN KEY (`venta_id`) REFERENCES `ventas` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `recibos` WRITE;
/*!40000 ALTER TABLE `recibos` DISABLE KEYS */;
INSERT INTO `recibos` (`id`, `cliente_direccion`, `cliente_documento`, `cliente_nombre`, `correlativo`, `created_at`, `fecha_emision`, `metodo_pago`, `monto_descuento`, `monto_impuesto`, `monto_subtotal`, `monto_total`, `numero_recibo`, `serie`, `tipo_comprobante`, `venta_id`) VALUES (1,'Av. José Pardo 450, Miraflores','45678912','Carlos Morales Mendoza','00000001','2026-12-06 19:08:59.616035','2026-12-05 19:08:59.605026','Efectivo',0.2,0.32,2,2.12,'B001-00000001','B001','BOLETA',1);
/*!40000 ALTER TABLE `recibos` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `roles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `roles` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `descripcion` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `nombre` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKldv0v52e0udsh2h1rs0r0gw1n` (`nombre`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `roles` WRITE;
/*!40000 ALTER TABLE `roles` DISABLE KEYS */;
INSERT INTO `roles` (`id`, `descripcion`, `nombre`) VALUES (1,'Administrador global del sistema','ADMIN'),(2,'Supervisión técnica, inventario y dispensación','FARMACEUTICO'),(3,'Operador de punto de venta en mostrador','CAJERO');
/*!40000 ALTER TABLE `roles` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `usuarios`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `usuarios` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `email` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password_hash` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `username` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `empleado_id` bigint NOT NULL,
  `rol_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_usuario_username` (`username`),
  UNIQUE KEY `idx_usuario_email` (`email`),
  UNIQUE KEY `UKk4h29kj0svtgwny54aho7es8l` (`empleado_id`),
  KEY `FKqf5elo4jcq7qrt83oi0qmenjo` (`rol_id`),
  CONSTRAINT `FKmp3bh77nis1qa4lu492l3p3yr` FOREIGN KEY (`empleado_id`) REFERENCES `empleados` (`id`),
  CONSTRAINT `FKqf5elo4jcq7qrt83oi0qmenjo` FOREIGN KEY (`rol_id`) REFERENCES `roles` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `usuarios` WRITE;
/*!40000 ALTER TABLE `usuarios` DISABLE KEYS */;
INSERT INTO `usuarios` (`id`, `activo`, `created_at`, `email`, `password_hash`, `updated_at`, `username`, `empleado_id`, `rol_id`) VALUES (1,0x01,'2026-12-06 19:08:58.413765','admin@farmacia.pe','$2a$10$B.gRcutP7XdqnRyIvnK1AefW/vO5Mo2j3mRp1HKQxZi5KU3q2DoE6','2026-12-06 19:08:58.413791','admin',1,1),(2,0x01,'2026-12-06 19:08:58.625706','tarrillo@gmail.com','$2a$10$6xZ8MYMd8r0KgVf5shON1eqJyVdUZcEzuwiRJMOyGFxEBIoin8Yf6','2026-12-06 19:08:58.625816','tarrillo',2,1),(3,0x01,'2026-12-06 19:08:58.799439','farma@farmacia.pe','$2a$10$2QJN07TWLoX3o4kwRg1IyuxHP0GzPufSrybeEhdKksCIFVk3PlXja','2026-12-06 19:08:58.799461','farmaceutico',3,2),(4,0x01,'2026-12-06 19:08:58.956853','cajero@farmacia.pe','$2a$10$o3aOn19m1a2kJyVTVM2qC.1E/BTW7yJ.14XyT0peGeyg89F3pYLP6','2026-12-06 19:08:58.956878','cajero',4,3);
/*!40000 ALTER TABLE `usuarios` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `ventas`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ventas` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `descuento_total` double NOT NULL,
  `estado` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `fecha` datetime(6) NOT NULL,
  `impuesto` double NOT NULL,
  `numero_venta` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `observaciones` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `subtotal` double NOT NULL,
  `total` double NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `cliente_id` bigint DEFAULT NULL,
  `metodo_pago_id` bigint NOT NULL,
  `usuario_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_venta_numero` (`numero_venta`),
  KEY `idx_venta_fecha` (`fecha`),
  KEY `idx_venta_cliente` (`cliente_id`),
  KEY `idx_venta_usuario` (`usuario_id`),
  KEY `idx_venta_metodo_pago` (`metodo_pago_id`),
  CONSTRAINT `FK4dgjhccl2uuo8swmxlxb4ipb5` FOREIGN KEY (`cliente_id`) REFERENCES `clientes` (`id`),
  CONSTRAINT `FKco9r9xjcdqtgd4nvnnolsr6ei` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `FKqiqbr3o6uw069s9h0ssjl7qxl` FOREIGN KEY (`metodo_pago_id`) REFERENCES `metodos_pago` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `ventas` WRITE;
/*!40000 ALTER TABLE `ventas` DISABLE KEYS */;
INSERT INTO `ventas` (`id`, `created_at`, `descuento_total`, `estado`, `fecha`, `impuesto`, `numero_venta`, `observaciones`, `subtotal`, `total`, `updated_at`, `cliente_id`, `metodo_pago_id`, `usuario_id`) VALUES (1,'2026-12-06 19:08:59.605145',0.2,'COMPLETADA','2026-12-05 19:08:59.605026',0.32,'VTA-2026-000001','Venta inicial de prueba',2,2.12,'2026-12-06 19:08:59.605243',1,1,4);
/*!40000 ALTER TABLE `ventas` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

