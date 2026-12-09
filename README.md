# Prueba técnica — Servicio de e-commerce

Aplicación para la prueba técnica de desarrollo con backend Spring Boot, MySQL y una interfaz inicial en Angular. El desarrollo se ha realizado paso a paso, documentando las decisiones de diseño.

## Estado actual

| Área | Estado |
| --- | --- |
| Proyecto Spring Boot y conexión local a MySQL | Preparado y en ejecución local |
| Esquema relacional | Definido en `database/schema.sql` |
| Productos | Endpoints CRUD implementados; el borrado está protegido si existen variantes |
| Variantes e inventario inicial | CRUD de variantes implementado; SKU autogenerado e inventario ligado a cada variante |
| Categorías | CRUD REST implementado; se puede cargar una categoría inicial desde la API |
| Pedidos, ítems y descuentos | CRUD de órdenes implementado; ítems y descuento se gestionan dentro del pedido |
| Usuarios, clientes y empleados | CRUD implementado; contraseñas BCrypt e inicio de sesión conectado a MySQL |
| Reportes | Endpoints implementados para productos activos, productos más vendidos y clientes frecuentes |
| Auditoría | Registro automático de acciones y consulta restringida a empleados; vista de historial en Angular |
| Angular | Interfaz inicial implementada para inicio de sesión, catálogo, pedidos, administración, reportes y auditoría |
| CI | GitHub Actions configurado para compilar y ejecutar `clean verify` en push y pull request |
| CD, Docker y SonarQube | Considerados para etapas posteriores; aún no configurados |
| Pruebas automatizadas | 67 pruebas unitarias de catálogo, órdenes, usuarios, login, reportes y hash de contraseñas pasan; el test de contexto aún no se ha ejecutado |

La compilación Maven del backend y de las fuentes de prueba terminó correctamente. Las 67 pruebas unitarias indicadas arriba pasaron; esto no reemplaza pruebas de integración contra MySQL ni el test de contexto de Spring.

## Alcance de la prueba

La prueba pide un servicio de e-commerce con backend Spring Boot y frontend con Node.js y TypeScript. El alcance identificado incluye gestión de productos, inventarios y órdenes, búsqueda de productos, consulta de productos activos, reportes de los cinco productos más vendidos y clientes frecuentes, y registro de auditoría. Los tres reportes ya están disponibles como endpoints REST.

La implementación se está organizando en módulos. Ya están implementados el catálogo, sus variantes, el inventario asociado, las categorías, los usuarios, la gestión transaccional de órdenes con sus descuentos y la auditoría de operaciones exitosas.

## Tecnologías

- Java 21.
- Spring Boot 4.2.0.
- Spring Web MVC para la API REST.
- Spring Data JPA para persistencia.
- Bean Validation para validar las solicitudes.
- Spring Security con autenticación HTTP Basic, formulario web y login REST contra las cuentas guardadas en MySQL.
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
  report/     Respuestas de los reportes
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
- El hash de contraseña nunca forma parte de la respuesta de API; se genera y valida con BCrypt. HTTP Basic, el formulario web y el login REST usan estas cuentas de negocio.

### Otras decisiones

- Se eligió MVC por capas para mantener el proyecto fácil de entender: `controller` recibe peticiones, `service` aplica reglas, `repository` persiste y `model` representa las entidades. No se está introduciendo una arquitectura hexagonal completa.
- Los controladores están separados por recurso. Por eso las variantes tienen `VariantController` y `VariantService`, aunque su ruta esté anidada bajo productos.
- La creación de un producto también crea su variante predeterminada e inventario inicial dentro de una transacción.
- El borrado de un producto se bloquea si tiene variantes asociadas. Primero pueden eliminarse sus variantes sin historial de pedidos y después el producto; si alguna variante aparece en una orden, se conserva para proteger ese historial. También queda pendiente decidir si conviene una baja lógica o archivado, independiente de `active`, que se deriva del stock.
- El borrado de una variante no elimina el producto padre. También elimina su fila de inventario; si era la última variante, el producto permanece con stock cero e `active=false`. No se permite borrar una variante referenciada por `order_item`.
- Una categoría no se puede eliminar mientras tenga productos asociados, por la relación y la FK restrictiva.
- La actualización actual usa `PUT` y `UpdateProductRequest`, que representa una actualización completa de los campos editables. No hay endpoint `PATCH` para actualizaciones parciales.

## Endpoints implementados

Todos los endpoints están bajo `/api`. El login es público; las demás rutas requieren autenticación y autorización según el rol.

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
| `GET` | `/api/orders` | Cliente: lista solo sus órdenes; empleado: permite filtrar por `userId` y `status` |
| `GET` | `/api/orders/{id}` | Cliente: obtiene solo una orden propia; empleado: puede consultar cualquiera |
| `POST` | `/api/orders` | Cliente: crea una orden para sí mismo; empleado: puede crearla para un cliente |
| `PUT` | `/api/orders/{id}` | Empleado: edita envío, opción aleatoria e ítems mientras esté pendiente |
| `PUT` | `/api/orders/{id}/status` | Empleado: cambia de pendiente a completada o cancelada |
| `DELETE` | `/api/orders/{id}` | Empleado: cancela una orden pendiente y devuelve existencias; no borra historial |
| `POST` | `/api/auth/login` | Inicia sesión con correo o número de identificación y devuelve el perfil sin datos sensibles |
| `GET` | `/api/auth/me` | Devuelve el perfil del usuario autenticado |
| `POST` | `/api/auth/logout` | Cierra la sesión y elimina la cookie de sesión |
| `GET` | `/api/audit-logs` | Consulta el historial de auditoría; admite filtros opcionales `userId`, `action`, `entityName`, `startDate` y `endDate` |
| `GET` | `/api/reports/active-products` | Lista productos con stock en al menos una variante, incluyendo el stock agregado |
| `GET` | `/api/reports/top-selling-products` | Devuelve hasta cinco productos ordenados por unidades vendidas en órdenes completadas |
| `GET` | `/api/reports/frequent-customers` | Devuelve hasta cinco clientes con cinco o más órdenes completadas en los últimos tres meses |

### Permisos por rol

- `CUSTOMER`: puede consultar productos y variantes; crear órdenes para su propio usuario y consultar únicamente sus órdenes. El backend valida que el `userId` enviado al crear una orden coincida con la cuenta autenticada. No puede editar, completar ni cancelar órdenes.
- `EMPLOYEE`: puede consultar y administrar usuarios, productos, variantes y órdenes; también puede consultar categorías y reportes. Las rutas `/api/discounts/**` están reservadas para este rol.
- La consulta de auditoría (`GET /api/audit-logs`) es exclusiva para empleados. El backend registra inicios de sesión exitosos y operaciones exitosas de creación, actualización y eliminación en usuarios, categorías, productos, variantes y órdenes. Cada evento guarda el usuario, la acción, la entidad, su ID, la fecha y datos técnicos de la petición; no almacena cuerpos de petición ni contraseñas.
- El login está disponible sin autenticación; `/api/auth/me` y el resto de rutas protegidas requieren una cuenta activa.

Los descuentos actuales no tienen un CRUD independiente: `order_discount` guarda el resultado calculado por las reglas de negocio para cada orden. La ruta de descuentos está protegida para empleados si se añade un módulo independiente después.

### Reportes

Los reportes responden JSON y devuelven una lista vacía cuando no hay resultados. El reporte de productos activos suma el stock de sus variantes y considera activo el producto si ese total es mayor que cero. El top de ventas agrupa las variantes por producto y cuenta únicamente órdenes completadas; muestra unidades vendidas e ingresos calculados con los precios guardados en cada ítem al momento de compra. El top de clientes frecuentes cuenta órdenes completadas en los tres meses móviles anteriores a la consulta, usando la zona horaria configurada en `app.discounts.zone`; solo incluye clientes que alcanzan cinco órdenes y los ordena por cantidad de órdenes.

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

`unitPriceAtPurchase`, subtotal, envío total, porcentaje y valor del descuento se calculan en el backend. En una orden normal (`randomOrder: false`), el cliente envía las variantes y cantidades. En una orden aleatoria (`randomOrder: true`), omite `items`: el backend elige cuatro variantes distintas con stock y agrega una unidad de cada una. En ambos casos se envían usuario y costo de envío.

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

Para pedir una orden aleatoria, envía el mismo cuerpo sin la propiedad `items` y cambia `randomOrder` a `true`. Si hay menos de cuatro variantes con existencias, la API responde `409 Conflict`.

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

`SecurityConfig` usa las cuentas de `users` para HTTP Basic, el formulario web y el endpoint de sesión. Se puede iniciar sesión con correo electrónico o número de identificación y la contraseña guardada como BCrypt. Las cuentas `INACTIVE` no pueden autenticarse. El login REST guarda el contexto de seguridad en una sesión HTTP; conserva la cookie `JSESSIONID` para las siguientes peticiones y usa `/api/auth/me` para consultar el perfil. Los roles `CUSTOMER` y `EMPLOYEE` se asignan como autoridades y las rutas de API aplican las restricciones descritas arriba. La excepción de CSRF aplica a `/api/**` para facilitar las pruebas actuales; debe revisarse antes de exponer el frontend.

Ejemplo de `POST /api/auth/login`:

```json
{
  "username": "ana@example.com",
  "password": "una-clave-segura"
}
```

La respuesta no contiene el hash de contraseña. En Postman conserva la cookie de sesión que retorna el login; también se mantiene HTTP Basic para probar los endpoints directamente.

## Siguientes etapas sugeridas

1. Definir la baja lógica/archivado del producto y completar las operaciones de inventario, incluida la consulta y actualización de existencias.
2. Probar manualmente la matriz de permisos y revisar CSRF antes de exponer la aplicación.
3. Implementar el ajuste de inventario cuando exista ese endpoint en el backend y conectar otras funciones pendientes.
4. Ampliar las pruebas de integración contra MySQL y agregar análisis estático con SonarQube; si aporta al despliegue, incorporar Docker y CD.

### Ventana semanal de descuentos

La ventana está configurada para los miércoles y jueves, entre las 17:00 y las 20:00, hora de Colombia (`America/Bogota`). El descuento se determina usando la fecha y hora local en que se crea la orden. Las 17:00 están incluidas y las 20:00 ya están fuera de la ventana. Los días, horas y zona están en `application.properties` (`app.discounts.days`, `app.discounts.start-time`, `app.discounts.end-time` y `app.discounts.zone`).

## Integración continua

El workflow `.github/workflows/ci.yml` corre en cada push y en los pull requests dirigidos a `develop` o `main`. Inicia un contenedor MySQL 8, ejecuta `database/schema.sql`, configura Java 21 y corre `./mvnw clean verify`. Por ahora valida compilación y pruebas; no publica ni despliega la aplicación.

## Frontend Angular

Se agregó una interfaz inicial en `frontend/`, creada con Angular 22 y TypeScript 6. Incluye inicio de sesión por correo o identificación, catálogo con imágenes asociadas por prefijo del nombre, variantes agregables al pedido, creación de órdenes, consulta del perfil de sesión e historial con detalle de órdenes propias. La navegación de clientes muestra tienda, perfil e historial; los empleados también pueden administrar todos los pedidos y tienen las secciones de usuarios, productos, inventario, variantes, categorías, reportes y auditoría. El backend sigue aplicando los permisos de cada operación.

El inicio de sesión conserva la sesión HTTP (`JSESSIONID`). El proxy de desarrollo de Angular reenvía `/api` al backend `http://localhost:8080`, por lo que no hace falta configurar CORS para ejecutar ambos localmente. La tienda crea órdenes normales con las variantes elegidas y órdenes aleatorias de cuatro variantes distintas con stock. Muestra el horario promocional de miércoles y jueves, de 17:00 a antes de 20:00 hora de Colombia; el backend calcula el 10% para pedido normal, el 50% para aleatorio y el total final. El inventario permite consultar existencias por variante y definir stock inicial al crear producto o variante; todavía no se puede ajustar stock desde la interfaz porque el backend no expone esa operación.

Abre dos terminales desde la raíz del repositorio. En PowerShell, selecciona Node 26 para la sesión actual (si ya es la versión activa, omite las dos primeras líneas):

```powershell
$env:Path = "$env:APPDATA\fnm\node-versions\v26.15.0\installation;$env:Path"
node --version
```

El resultado debe ser `v26.15.0`. Luego ejecuta el backend en una terminal:

```powershell
.\mvnw.cmd spring-boot:run
```

```powershell
cd frontend
npm install
npm start
```

La interfaz queda en `http://localhost:4200`. Inicia sesión con una cuenta que ya exista en la base de datos. Para compilar la aplicación Angular:

```powershell
npm run build
```
