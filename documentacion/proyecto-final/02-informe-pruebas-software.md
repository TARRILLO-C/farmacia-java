# Informe de Pruebas de Software (Taller de Testing — avance 60 %)

## 1. Conceptos de testing aplicados

| Concepto | Cómo se aplica en el SGF |
|---|---|
| **Prueba unitaria** | Se prueba una clase aislada, reemplazando sus dependencias por *mocks* (Mockito). Ej.: `VentaServiceTest`, `VentaAnulacionYLotesTest`, `MantenimientoSchedulerTest`, `LoginAttemptServiceTest`. |
| **Prueba de integración** | Se levanta el contexto completo de Spring con una BD H2 en memoria (modo MySQL) y se llaman los endpoints HTTP con MockMvc: filtros, seguridad, validación, servicios y JPA juntos (`SeguridadApiIntegrationTest`, `FarmaciaApplicationTests`). |
| **Caja negra** | Particiones de equivalencia y valores límite sobre las reglas de entrada (`ValidacionDtoTest`: precio 0 / 99 999.99 / 100 000, DNI de 7-8-9 dígitos, fecha de hoy vs. futura). |
| **Caja blanca** | Se recorren las ramas del código: venta ya anulada, fuera de turno, sin motivo, lote vencido, lote de otro producto; cobertura de líneas y ramas medida con JaCoCo. |
| **Pruebas parametrizadas** | `@ParameterizedTest` con varios valores inválidos para un mismo caso (códigos de producto, contraseñas débiles, DNI). |
| **Regresión** | Las 98 pruebas se ejecutan en cada `push` y Pull Request (GitHub Actions); un PR que rompa una regla no se integra. |
| **Patrón AAA** | Cada prueba sigue *Arrange – Act – Assert* y tiene un `@DisplayName` legible en español. |
| **Dobles de prueba** | *Mocks* de repositorios, `SimpleMeterRegistry` para métricas y un reloj controlable (`Clock`) para simular el paso del tiempo en el bloqueo del login sin esperar 15 minutos. |

**Herramientas:** JUnit 5 (Jupiter), Mockito, Spring Boot Test + MockMvc, H2 Database, Jakarta Bean Validation, JaCoCo, Maven Surefire, GitHub Actions.

## 2. Ejecución

```bash
cd backend
./mvnw clean verify          # compila, ejecuta todas las pruebas y genera la cobertura
# Reporte de cobertura: backend/target/site/jacoco/index.html
# Resultados por clase: backend/target/surefire-reports/
```

Las pruebas ya **no requieren MySQL**: el perfil `test` (`src/test/resources/application-test.properties`) usa H2 en memoria y desactiva los cron jobs.

## 3. Resultados (6/12/2026)

| Clase de prueba | Tipo | Casos | Resultado |
|---|---|:---:|:---:|
| `ValidacionDtoTest` | Unitaria – caja negra | 21 | ✅ |
| `SeguridadApiIntegrationTest` | Integración + seguridad | 16 | ✅ |
| `VentaServiceTest` | Unitaria | 9 | ✅ |
| `MetodoPagoServiceTest` | Unitaria | 8 | ✅ |
| `VentaAnulacionYLotesTest` | Unitaria – caja blanca | 8 | ✅ |
| `ProductoServiceTest` | Unitaria | 7 | ✅ |
| `ConsultaDocumentoServiceTest` | Unitaria | 7 | ✅ |
| `MantenimientoSchedulerTest` | Unitaria | 5 | ✅ |
| `LoginAttemptServiceTest` | Unitaria | 5 | ✅ |
| `ReciboServiceTest` | Unitaria | 4 | ✅ |
| `JwtTokenProviderTest` | Unitaria | 2 | ✅ |
| `DocumentoIdentidadTest` | Unitaria | 2 | ✅ |
| `MetodoPagoApiIntegrationTest` | Integración (API + roles) | 3 | ✅ |
| `FarmaciaApplicationTests` | Integración (arranque) | 1 | ✅ |
| **Total** | | **98** | **98 OK, 0 fallos** |

Antes de esta entrega había 31 pruebas y la de arranque (`contextLoads`) fallaba sin un MySQL local.

### Cobertura (JaCoCo)

| Alcance | Líneas |
|---|:---:|
| Proyecto completo | 49.8 % (1 551 / 3 112) — ramas 31.3 % |
| `VentaServiceImpl` (venta, FEFO, anulación) | 82 % |
| `MetodoPagoServiceImpl` (métodos de pago) | 85 % |
| `LoginAttemptService`, `ReciboServiceImpl`, `DocumentoIdentidad`, `AuthController`, `SecurityConfig` | 100 % |
| `MantenimientoScheduler` | 97 % |
| `RequestTracingFilter` | 90 % |
| `ConsultaDocumentoServiceImpl` | 89 % |

Las clases sin cubrir son sobre todo CRUD simples de catálogos y el `DataInitializer`; son el siguiente objetivo (meta: 60 % de líneas).

## 4. Casos de prueba destacados

| ID | Caso | Entrada | Resultado esperado | Estado |
|---|---|---|---|:---:|
| VAL-01 | Producto con datos inválidos | código `A B<script>`, nombre `X`, precio −5, stock −1, caducidad 2020 | 400 con error por campo en `data` | ✅ |
| VAL-02 | JSON malformado | `{"nombre": ` | 400 sin nombre de excepción en el mensaje | ✅ |
| VAL-03 | Anular sin motivo | `{"motivo":""}` | 400 `data.motivo` | ✅ |
| VAL-04 | Id con tipo incorrecto | `GET /ventas/abc` | 400 | ✅ |
| VTA-01 | FEFO con lote vencido activo | lote vencido (50) + vigente (8), pedido 10 | 400 «Stock insuficiente»; el vencido no se toca | ✅ |
| VTA-02 | Lote de otro producto | `loteId` de Amoxicilina en venta de Ibuprofeno | 400 «no pertenece» | ✅ |
| ANU-01 | Anulación válida | venta de hoy, 5 unid., caja abierta | ANULADA, stock 8→13, caja −29.50, movimiento ANULACION | ✅ |
| ANU-02 | Doble anulación | venta ya ANULADA | 400, sin cambios de stock | ✅ |
| ANU-03 | Fuera de turno | venta de hace 3 días, sin caja abierta | 400 | ✅ |
| MAN-01 | Job de lotes vencidos | 1 lote vencido con 12 unid. | lote inactivo, ejecución registrada | ✅ |
| MAN-02 | Fallo de job | repositorio lanza excepción | ejecución registrada como fallida | ✅ |

## 5. Pruebas del frontend

- `npx tsc --noEmit` (tipado estático) y `npm run build` se ejecutan en CI.
- Validación manual de cada formulario: los mensajes aparecen bajo el campo, el envío se bloquea mientras haya errores y los errores 400 del backend se pintan en el campo correspondiente.

## 6. Observaciones levantadas durante las pruebas

| # | Hallazgo | Corrección |
|---|---|---|
| 1 | `contextLoads` dependía de un MySQL en el puerto 3307 | Perfil `test` con H2 |
| 2 | La venta FEFO podía descontar stock de **lotes vencidos** | Se filtran los lotes vencidos y se rechaza un lote vencido elegido a mano |
| 3 | Se podía vender indicando un lote de **otro producto** | Validación de pertenencia del lote |
| 4 | El formulario de compras enviaba `numeroComprobante`, `codigoLote`, `precioCompraUnitario`, que el backend no reconocía (la compra siempre fallaba) | `@JsonAlias` en `CompraRequestDTO` / `DetalleCompraRequestDTO` |
| 5 | La anulación estaba modelada (BPMN 05) pero el endpoint no existía (404) | Implementado con sus reglas y pruebas |
| 6 | Los puntos de Cliente Amigo podían quedar negativos al revertir | Saldo mínimo 0 |
| 7 | Varios formularios ocultaban los errores del backend («fallback local») | Ahora se muestran por campo |
| 8 | Una venta con un método de pago desconocido **creaba un método nuevo** al vuelo, y se podía vender con un método desactivado; el POS tenía las opciones fijas en el código (y «Transferencia» se guardaba como Efectivo) | El método debe existir y estar activo; el POS carga los métodos del backend y envía su ID. Nueva pantalla **Métodos de pago** (ADMIN), sin duplicados y sin desactivar el último activo |
