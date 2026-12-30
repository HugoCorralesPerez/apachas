# Apachas

Aplicación web para repartir gastos en grupo: apuntas quién ha pagado cada cosa y calcula cómo quedar en paz con **el menor número de pagos posible**.

![Saldos de un grupo y pagos necesarios para saldarlos](docs/saldos.png)

**Java 21 · Spring Boot 4 · Spring Security · JPA/Hibernate · PostgreSQL · Flyway · JavaScript sin frameworks · Docker**

## Qué hace

- Grupos con varias monedas y personas **con o sin cuenta**. Quien se une después por enlace puede reclamar su nombre y conserva sus gastos.
- Reparto a partes iguales, por partes, por porcentaje o con cantidades exactas.
- Saldos, pagos entre personas, totales por categoría, buscador e historial de cambios.
- Exportación a CSV preparada para Excel.

## Probarlo

Solo hace falta Java 21. Arranca con una base de datos en memoria y datos de ejemplo:

```bash
./mvnw spring-boot:run
```

Abre <http://localhost:8080> y entra con `demo@apachas.test` / `demo1234`. La documentación de la API está en <http://localhost:8080/docs>.

Con PostgreSQL y datos persistentes:

```bash
docker compose up --build
```

| Variable | Para qué sirve | Por defecto |
|---|---|---|
| `DB_PASSWORD` | Contraseña de PostgreSQL | `apachas` |
| `COOKIE_SECURE` | Ponla a `true` si la sirves por HTTPS | `false` |
| `DEMO_DATA` | Crea la cuenta y los grupos de ejemplo | `false` en Docker |

## El problema interesante: pagar lo menos posible

Si Ana debe 10 € a Luis y Luis debe 10 € a Marta, basta un pago de Ana a Marta. En general, un conjunto de *k* personas cuyos saldos suman cero se salda con *k − 1* pagos. Si se puede dividir en grupitos que ya suman cero por separado, cada uno ahorra un pago más:

```
Saldos: −6, −5, +5, +3, +3

Voraz (quien más debe paga a quien más ha puesto):   4 pagos
Óptimo ({−5, +5} por un lado y {−6, +3, +3} por otro): 3 pagos
```

Minimizar pagos equivale, por tanto, a encontrar el **máximo número de subconjuntos de suma cero**, que es un problema NP-difícil. [`DebtSimplifier`](src/main/java/com/hugocorrales/apachas/settlement/DebtSimplifier.java) lo resuelve con programación dinámica sobre máscaras de bits, en O(n·2ⁿ). Con más de 18 personas con saldo pendiente recurre al algoritmo voraz, y la interfaz avisa de que quizá no sea la solución más corta.

Las pruebas lo comparan con una búsqueda exhaustiva en 400 grupos aleatorios.

## Decisiones de diseño

- **Dinero en céntimos enteros**, nunca en `double`. El reparto usa el método de los restos mayores: la suma de las partes siempre coincide con el total ([`SplitCalculator`](src/main/java/com/hugocorrales/apachas/expense/SplitCalculator.java)).
- **Los saldos se calculan, no se guardan.** Salen de consultas agregadas, así que no pueden desincronizarse de los gastos.
- **Bloqueo optimista** (`@Version`): si dos personas editan el mismo gasto a la vez, la segunda recibe un `409` en lugar de pisar el cambio de la primera.
- **Sesión con cookie `HttpOnly` y token CSRF** en vez de JWT en el navegador. La web y la API comparten origen, y así JavaScript no puede leer la credencial.
- **La base de datos también valida.** Claves foráneas compuestas impiden que en un gasto pague alguien de otro grupo.
- **404 para quien no es del grupo**, no 403, para no revelar qué grupos existen.

## Estructura

```
src/main/java/com/hugocorrales/apachas
├── user         registro y sesión
├── group        grupos, personas, invitaciones y control de acceso
├── expense      gastos, reparto y exportación
├── settlement   saldos, pagos y algoritmo de simplificación
├── activity     historial
├── common       errores y formato de dinero
└── config       seguridad y datos de ejemplo
src/main/resources
├── db/migration esquema SQL (Flyway)
└── static       la web
```

## Pruebas

```bash
./mvnw verify
```

Hay pruebas unitarias de los dos algoritmos, incluidas algunas con miles de datos aleatorios, y pruebas de integración que recorren la API, los permisos y la concurrencia. GitHub Actions las ejecuta con H2 y con PostgreSQL.

## Limitaciones conocidas

- No hay límite de intentos de inicio de sesión ni recuperación de contraseña.
- Las sesiones se guardan en memoria: al reiniciar el servidor hay que volver a entrar.
- Cada grupo usa una sola moneda, sin conversión.

## Licencia

[MIT](LICENSE) © 2026 Hugo Corrales Pérez
