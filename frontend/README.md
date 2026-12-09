# Frontend Angular

Interfaz inicial del e-commerce, desarrollada con Angular 22 y TypeScript 6.

## Ejecutar en local

Requiere Node.js 26. Si PowerShell está usando otra versión instalada por `fnm`, selecciona la ruta de Node 26 para esta terminal:

```powershell
$env:Path = "$env:APPDATA\fnm\node-versions\v26.15.0\installation;$env:Path"
node --version
```

Desde la raíz del repositorio, ejecuta el backend en una terminal:

```powershell
.\mvnw.cmd spring-boot:run
```

En otra terminal:

```powershell
cd frontend
npm install
npm start
```

Abre `http://localhost:4200`. El servidor de desarrollo reenvía `/api` a `http://localhost:8080`; inicia sesión con un usuario existente en la base de datos.

## Funcionalidad actual

- Inicio de sesión con correo o número de identificación mediante la sesión HTTP del backend.
- Catálogo de productos activos con variantes disponibles, búsqueda y filtros por categoría y precio, ordenamiento, imágenes asociadas por prefijo del nombre y carrito para crear órdenes.
- Perfil con los datos de sesión e historial de pedidos propios con detalle de productos, cantidades, envío y descuentos.
- Administración de pedidos para empleados: consultar todos, filtrar por cliente o estado, crear, editar órdenes pendientes, completar y cancelar pedidos.
- CRUD de usuarios, productos, variantes y categorías.
- Consulta de existencias agrupadas por producto y variante.
- Panel de reportes para productos activos, productos más vendidos y clientes frecuentes.
- Vista de auditoría para empleados, con usuario, acción, entidad, fecha y detalles técnicos del evento.

El perfil muestra los datos que entrega `/api/auth/me` (nombre, correo, identificación, rol e ID). El resumen consulta los pedidos completados de los últimos tres meses para indicar si la cuenta cumple el criterio de cliente frecuente y muestra los descuentos estimados para cada modalidad. El resumen permite crear una orden con las variantes elegidas o una orden aleatoria de cuatro variantes con stock. El frontend envía un costo de envío fijo de $2.000 COP. El descuento promocional aplica miércoles y jueves, entre las 17:00 y antes de las 20:00 (hora de Colombia): 10% para pedidos normales y 50% para aleatorios. El backend calcula y confirma el descuento y el total finales, además de validar las existencias.

El backend aún no ofrece un endpoint para modificar existencias. Por eso, el inventario es de solo lectura y el stock se define al crear productos o variantes.

Para generar el build de producción, desde `frontend/` ejecuta `npm run build`.
