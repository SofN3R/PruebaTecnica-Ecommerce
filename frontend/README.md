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
- Catálogo de productos activos con variantes disponibles, búsqueda, espacios reservados para imágenes y carrito para crear órdenes.
- CRUD de usuarios, productos, variantes y categorías.
- Consulta de existencias agrupadas por producto y variante.

El costo de envío se captura en el resumen del pedido. Descuentos, total final y validación de existencias los calcula el backend.

El backend aún no ofrece un endpoint para modificar existencias. Por eso, el inventario es de solo lectura y el stock se define al crear productos o variantes.

Para generar el build de producción, desde `frontend/` ejecuta `npm run build`.
