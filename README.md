# Prueba técnica — Servicio de e-commerce

Backend para la prueba técnica de desarrollo. El proyecto se está construyendo paso a paso con Spring Boot y MySQL; el frontend Angular, la auditoría y los reportes todavía están pendientes.

## Estado actual

| Área | Estado |
| --- | --- |
| Proyecto Spring Boot y conexión local a MySQL | Preparado y en ejecución local |
| Esquema relacional | Definido en `database/schema.sql` |
| Productos | Endpoints CRUD implementados; el borrado está protegido si existen variantes |
| Variantes e inventario inicial | CRUD de variantes implementado; SKU autogenerado e inventario ligado a cada variante |
| Categorías | CRUD REST implementado; se puede cargar una categoría inicial desde la API |
| Pedidos, ítems y descuentos | CRUD de órdenes implementado; ítems y descuento se gestionan dentro del pedido |
| Usuarios, clientes y empleados | CRUD implementado; las contraseñas se guardan con BCrypt |
| Auditoría y reportes | Modelo de datos definido; lógica y endpoints pendientes |
| Angular | Pendiente |
| CI | GitHub Actions configurado para compilar y ejecutar `clean verify` en push y pull request |
| CD, Docker y SonarQube | Considerados para etapas posteriores; aún no configurados |
| Pruebas automatizadas | 51 pruebas unitarias de producto, variante, categoría, órdenes, usuarios y hash de contraseñas pasan; el test de contexto aún no se ha ejecutado |

La compilación Maven del backend y de las fuentes de prueba terminó correctamente. Las 51 pruebas unitarias indicadas arriba pasaron; esto no reemplaza pruebas de integración contra MySQL ni el test de contexto de Spring.

## Alcance de la prueba

La prueba pide un servicio de e-commerce con backend Spring Boot y frontend con Node.js y TypeScript. El alcance identificado incluye gestión de productos, inventarios y órdenes, búsqueda de productos, consulta de productos activos, reportes de los cinco productos más vendidos y clientes frecuentes, y registro de auditoría.

La implementación se está organizando en módulos. Ya están implementados el catálogo, sus variantes, el inventario asociado, las categorías, los usuarios y la gestión transaccional de órdenes con sus descuentos.

## Tecnologías

- Java 21.
- Spring Boot 4.2.0.
- Spring Web MVC para la API REST.
- Spring Data JPA para persistencia.
- Bean Validation para validar las solicitudes.
- Spring Security, actualmente con autenticación HTTP Basic y formulario de inicio de sesión para desarrollo.
- MySQL.
- Angular 22 y TypeScript 7 para el frontend, previstos para una etapa posterior.
- CI con GitHub Actions. CD, Docker y análisis estático con SonarQube quedan para etapas posteriores.

## Cómo comenzó el desarrollo

1. Se leyó el documento de la prueba y se identificaron sus entidades y funcionalidades principales.
2. Se diseñó un modelo entidad-relación antes de construir los módulos, dejando explícitas las reglas que el documento no precisaba.
3. Se eligió una organización MVC por capas, sencilla de mantener para el tamaño de la prueba, en vez de introducir una arquitectura hexagonal completa.
4. Se creó el proyecto Spring Boot, se instaló MySQL Server y se estableció la conexión local desde la aplicación.
5. Se preparó el esquema SQL y se inició el módulo de productos, usando DTO para separar las solicitudes/respuestas de las entidades JPA.
6. Se añadieron variantes e inventario al flujo de creación de productos: cada producto nace con una variante predeterminada y un registro de inventario.

## Organización del backend

El código Java está bajo `src/main/java/ecommerce/pruebaTecnicaTGS`:

```text
config/       Configuración transversal, actualmente Spring Security
controller/   Controladores REST; traducen HTTP a llamadas a servicios
dto/
  product/    Solicitudes y respuestas del módulo de productos
  variant/    Solicitudes y respuestas del módulo de variantes
  category/   Solicitudes y respuestas del módulo de categorías
  order/      Solicitudes y respuestas del módulo de órdenes
  user/       Solicitudes y respuestas del módulo de usuarios y perfiles
model/        Entidades JPA y relaciones
repository/   Acceso a datos mediante Spring Data JPA
service/      Reglas de negocio y coordinación transaccional
```

`database/schema.sql` crea la base `ecommerce_tgs` y sus tablas. La aplicación usa `spring.jpa.hibernate.ddl-auto=validate`: Hibernate valida que el esquema exista y coincida con las entidades; no crea ni modifica tablas automáticamente.

## Modelo de datos y decisiones

El esquema actual contiene las tablas `category`, `product`, `variant`, `inventory`, `users`, `customer`, `employee`, `orders`, `order_item`, `order_discount` y `audit_logs`.

### Productos, variantes e inventario

- `product` contiene los datos comunes del artículo. El precio actual está en el producto.
- `variant` representa cada unidad vendible que se controla por separado. Un producto simple también tiene una variante: la variante predeterminada.
- `inventory` tiene una existencia asociada a cada variante. El `initialStock` recibido al crear el producto corresponde únicamente a su variante predeterminada.
- El stock total del producto se calcula sumando el stock de sus variantes. No se guarda otra copia del stock en `product`, para evitar que los dos valores queden desincronizados.
- Un producto se considera activo cuando el stock total de sus variantes es mayor que cero. `active` es un valor derivado en las respuestas; no se persiste como columna de `product`.
- `units_sold` no se almacena en inventario: cuando existan pedidos, las unidades vendidas podrán calcularse a partir de `order_item`.
- Cada SKU identifica una variante y debe ser único. El código lo genera el backend:
  - Variante predeterminada: `P000{idProducto}-DEF` (por ejemplo, `P0001-DEF`).
  - Variante adicional: `P000{idProducto}-V00{idVariante}` (por ejemplo, `P0001-V002`).
- El esquema SQL y la entidad JPA ya declaran el SKU como único.

### Pedidos y descuentos acordados

Estas reglas resuelven ambigüedades del enunciado y están implementadas en el servicio:

- Un cliente frecuente es quien completó cinco o más órdenes en los últimos tres meses.
- El perfil `customer` persiste `frequent_customer`. Se recalcula al crear una orden y al completar una; el backend verifica el conteo de órdenes completadas en los últimos tres meses para decidir el descuento.
- El descuento del 10 % por ventana de tiempo y el del 50 % por pedido aleatorio no se acumulan entre sí.
- El descuento adicional del 5 % por cliente frecuente puede sumarse al descuento aplicable del 10 % o del 50 %.
- Los descuentos se calculan a nivel de orden, no por producto.
- El envío se cobra una vez por orden.
- `order_item` conserva la cantidad y el precio unitario al momento de la compra, para que los cambios posteriores de precio no alteren el historial.
- `order_discount` guarda un único registro por orden con el descuento calculado, el porcentaje, el monto y las banderas de cliente frecuente/pedido aleatorio. El cliente no envía ni modifica manualmente los descuentos.
- Para los totales se definió: `subtotal` como suma de ítems, `total` como subtotal más envío y `final_amount` como total menos el descuento.
- El 10 % y el 50 % solo se habilitan dentro de la ventana de tiempo configurada. El 50 % requiere además que se haya seleccionado pedido aleatorio; ambos porcentajes base son excluyentes. Si el cliente es frecuente, se agregan cinco puntos porcentuales al porcentaje que corresponda.
- Al crear una orden se verifica y descuenta el stock de cada variante dentro de la misma transacción. Las filas de inventario se bloquean durante la operación para evitar vender existencias concurrentemente.
- Una orden inicia como `PENDING`. Solo una orden pendiente puede editarse o cambiar a `COMPLETED`/`CANCELLED`. Cancelar devuelve las cantidades al inventario; una orden completada conserva su historial.
- El usuario que realiza una orden debe tener rol `CUSTOMER`, un perfil de cliente y estado `ACTIVE`. Los perfiles `CUSTOMER` y `EMPLOYEE` se crean/actualizan junto con el usuario. `frequent_customer` se devuelve en el perfil del cliente, pero no se acepta como dato editable en el JSON.
- El hash de contraseña nunca forma parte de la respuesta de API; se genera con BCrypt. La autenticación HTTP Basic existente todavía usa el usuario de desarrollo generado por Spring Boot, no estas cuentas de negocio.

### Otras decisiones

- Se eligió MVC por capas para mantener el proyecto fácil de entender: `controller` recibe peticiones, `service` aplica reglas, `repository` persiste y `model` representa las entidades. No se está introduciendo una arquitectura hexagonal completa.
- Los controladores están separados por recurso. Por eso las variantes tienen `VariantController` y `VariantService`, aunque su ruta esté anidada bajo productos.
- La creación de un producto también crea su variante predeterminada e inventario inicial dentro de una transacción.
- El borrado de un producto se bloquea si tiene variantes asociadas. Primero pueden eliminarse sus variantes sin historial de pedidos y después el producto; si alguna variante aparece en una orden, se conserva para proteger ese historial. También queda pendiente decidir si conviene una baja lógica o archivado, independiente de `active`, que se deriva del stock.
- El borrado de una variante no elimina el producto padre. También elimina su fila de inventario; si era la última variante, el producto permanece con stock cero e `active=false`. No se permite borrar una variante referenciada por `order_item`.
- Una categoría no se puede eliminar mientras tenga productos asociados, por la relación y la FK restrictiva.
- La actualización actual usa `PUT` y `UpdateProductRequest`, que representa una actualización completa de los campos editables. No hay endpoint `PATCH` para actualizaciones parciales.

## Endpoints implementados

Todos los endpoints están bajo `/api` y requieren autenticación con la configuración actual de Spring Security.

| Método | Ruta | Descripción |
| --- | --- | --- |
| `GET` | `/api/categories` | Lista las categorías |
| `GET` | `/api/categories/{id}` | Obtiene una categoría |
| `POST` | `/api/categories` | Crea una categoría con código único |
| `PUT` | `/api/categories/{id}` | Actualiza código, nombre y descripción |
| `DELETE` | `/api/categories/{id}` | Elimina la categoría si no tiene productos asociados |
| `GET` | `/api/products` | Lista productos; permite filtrar con `name`, `brand`, `categoryId` y `active` |
| `GET` | `/api/products/{id}` | Obtiene un producto y su stock agregado |
| `POST` | `/api/products` | Crea un producto, su variante predeterminada y su inventario inicial |
| `PUT` | `/api/products/{id}` | Actualiza todos los campos editables del producto |
| `DELETE` | `/api/products/{id}` | Elimina el producto si no tiene variantes; si tiene, responde conflicto |
| `POST` | `/api/products/{productId}/variants` | Crea una variante adicional y su inventario inicial |
| `GET` | `/api/products/{productId}/variants` | Lista las variantes con su SKU y stock |
| `GET` | `/api/products/{productId}/variants/{variantId}` | Obtiene una variante perteneciente a ese producto |
| `PUT` | `/api/products/{productId}/variants/{variantId}` | Actualiza los atributos descriptivos de una variante; conserva SKU y stock |
| `DELETE` | `/api/products/{productId}/variants/{variantId}` | Elimina variante e inventario; responde conflicto si existe en pedidos |
| `GET` | `/api/users` | Lista usuarios y el perfil de cliente o empleado, sin incluir hashes de contraseña |
| `GET` | `/api/users/{id}` | Obtiene un usuario y su perfil |
| `POST` | `/api/users` | Crea usuario y su perfil `CUSTOMER` o `EMPLOYEE`; hashea la contraseña |
| `PUT` | `/api/users/{id}` | Actualiza los datos y el perfil; cambia la contraseña solo si se envía una nueva |
| `DELETE` | `/api/users/{id}` | Elimina el usuario si no tiene órdenes asociadas |
| `GET` | `/api/orders` | Lista órdenes; admite filtros `userId` y `status` |
| `GET` | `/api/orders/{id}` | Obtiene la orden, sus ítems y el descuento aplicado |
| `POST` | `/api/orders` | Crea una orden con ítems, calcula descuentos y descuenta inventario |
| `PUT` | `/api/orders/{id}` | Edita envío, opción aleatoria e ítems mientras la orden esté pendiente |
| `PUT` | `/api/orders/{id}/status` | Cambia de pendiente a completada o cancelada |
| `DELETE` | `/api/orders/{id}` | Cancela una orden pendiente y devuelve sus existencias; no borra el historial |

### Crear un producto

`sku` no se envía: se genera automáticamente. La categoría indicada debe existir antes de crear el producto.

```json
{
  "name": "Marcador Sharpie",
  "categoryId": 1,
  "brand": "Sharpie",
  "description": "Marcador permanente",
  "price": 2500.00,
  "initialStock": 5
}
```

### Crear una variante adicional

```json
{
  "type": "COLOR",
  "color": "Morado",
  "size": null,
  "initialStock": 3
}
```

La respuesta de creación de variante incluye el SKU generado.

La actualización de variante recibe los atributos `type`, `color` y `size`. No cambia su SKU ni la cantidad en inventario; el stock se administra por separado.

### Crear un usuario cliente

El usuario debe tener un perfil que coincida con su rol. La contraseña se recibe en texto solo para procesarla y nunca se devuelve en respuestas.

```json
{
  "numberIdentification": "10203040",
  "firstName": "Ana",
  "lastName": "Pérez",
  "password": "una-clave-segura",
  "phoneNumber": "3001234567",
  "email": "ana@example.com",
  "role": "CUSTOMER",
  "customerProfile": {
    "city": "Bogotá",
    "address": "Calle 1 # 2-3"
  }
}
```

Para un usuario con rol `EMPLOYEE`, se envía `employeeProfile` con `position` y, opcionalmente, `permissions`, en lugar de `customerProfile`.

### Crear una orden

`unitPriceAtPurchase`, subtotal, envío total, porcentaje y valor del descuento se calculan en el backend. El cliente solo envía las variantes, cantidades, usuario, costo de envío y si solicitó pedido aleatorio.

```json
{
  "userId": 1,
  "randomOrder": false,
  "shippingCost": 5000.00,
  "items": [
    { "variantId": 2, "quantity": 2 },
    { "variantId": 3, "quantity": 1 }
  ]
}
```

La respuesta incluye el precio unitario fijado al momento de compra. Las órdenes se pueden filtrar, por ejemplo, con `/api/orders?userId=1&status=COMPLETED`.

## Configuración local

### 1. Crear la base de datos

Ejecuta `database/schema.sql` desde MySQL Workbench conectado al servidor local. El script crea la base `ecommerce_tgs` y las tablas. Después, agrega al menos una categoría para poder crear productos; por ejemplo:

```sql
INSERT INTO category (code, name, description)
VALUES ('PAPELERIA', 'Papelería', 'Productos de papelería');
```

### 2. Configurar conexión

La aplicación toma estos valores de variables de entorno:

```text
DB_URL=jdbc:mysql://localhost:3306/ecommerce_tgs
DB_USERNAME=<usuario MySQL>
DB_PASSWORD=<contraseña MySQL>
```

También hay valores predeterminados locales en `application.properties` (`root` y contraseña vacía). Para una configuración local diferente, define las variables en IntelliJ, en la configuración de ejecución de Spring Boot. No guardes credenciales reales en Git.

### 3. Ejecutar

Desde la raíz del proyecto, con Java 21 instalado:

```powershell
.\mvnw.cmd spring-boot:run
```

La API queda en `http://localhost:8080`. La base debe estar creada antes de iniciar la aplicación, porque JPA valida el esquema al arrancar.

### Autenticación durante desarrollo

`SecurityConfig` protege todas las rutas con Spring Security y habilita HTTP Basic y formulario de inicio de sesión. En el estado actual, Spring Boot genera un usuario local predeterminado y muestra su contraseña en los logs al iniciar la aplicación. Por ahora no se han conectado las tablas `users`, `customer` y `employee` al proceso de autenticación ni se han configurado roles de negocio. La excepción de CSRF aplica a `/api/**` para facilitar las pruebas actuales; debe revisarse al integrar autenticación real y el frontend.

## Siguientes etapas sugeridas

1. Definir la baja lógica/archivado del producto y completar las operaciones de inventario, incluida la consulta y actualización de existencias.
2. Desarrollar auditoría y reportes exigidos por la prueba.
3. Conectar las cuentas de negocio con el proceso de autenticación/autorización.
4. Construir el frontend Angular y conectarlo a la API.
5. Ampliar las pruebas de integración contra MySQL y agregar análisis estático con SonarQube; si aporta al despliegue, incorporar Docker y CD.

### Ventana semanal de descuentos

La ventana está configurada para los martes y jueves, entre las 18:00 y las 21:00, hora de Colombia (`America/Bogota`). El descuento se determina usando la fecha y hora local en que se crea la orden. Las 18:00 están incluidas y las 21:00 ya están fuera de la ventana. Los días, horas y zona están en `application.properties` (`app.discounts.days`, `app.discounts.start-time`, `app.discounts.end-time` y `app.discounts.zone`).

## Integración continua

El workflow `.github/workflows/ci.yml` corre en cada push y en los pull requests dirigidos a `develop` o `main`. Inicia un contenedor MySQL 8, ejecuta `database/schema.sql`, configura Java 21 y corre `./mvnw clean verify`. Por ahora valida compilación y pruebas; no publica ni despliega la aplicación.
