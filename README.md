# PetSalud · Evaluación sumativa de la semana 6

Backend Spring Boot con autenticación HTTP Basic por correo y contraseña, autorización con los roles del caso y pruebas de Cita, ExpedienteMedico, Mascota y Venta.

## Ejecutar las pruebas

Requisitos: JDK 17, JAVA_HOME configurado y acceso a Maven Central la primera vez. El Maven Wrapper fija Maven 3.9.9. Las pruebas no necesitan MySQL ni datos previos.

| Plataforma | Comando |
| --- | --- |
| Windows PowerShell | `.\mvnw.cmd -B clean test` |
| Linux/macOS | `sh ./mvnw -B clean test` |

JUnit Jupiter ejecuta los casos, Mockito simula repositorios en las pruebas unitarias y Spring Boot Test usa MockMvc y H2 para comprobar la cadena de filtros y la persistencia. Mockito usa el generador por subclases (las pruebas solo simulan interfaces). Surefire genera XML en target/surefire-reports y JaCoCo genera HTML y XML en target/site/jacoco. La carpeta evidencias conserva la consola de Maven y los reportes XML de la entrega. El HTML de JaCoCo se genera al ejecutar las pruebas. La acción de GitHub ejecuta la misma suite en cada push y pull request.

## Ejecutar el backend local

Crea una base MySQL vacía y configura PETSALUD_DB_URL, PETSALUD_DB_USER y PETSALUD_DB_PASSWORD en el entorno. Para inicializar **solo una base local de desarrollo**, configura PETSALUD_DDL_AUTO=update. El valor predeterminado validate requiere un esquema existente. Ejecuta el Wrapper con el objetivo spring-boot:run.

Registro público: POST /api/usuarios/registro con email, password y datos de perfil en JSON. El servidor asigna CLIENTE y guarda el hash BCrypt. Las cuentas VETERINARIO y ADMIN se provisionan fuera del registro público con BCrypt y el rol correspondiente. Las cuentas de prueba pertenecen únicamente al entorno H2. Una base anterior con contraseñas sin hash requiere restablecimiento de claves antes de habilitar el acceso.

Para escrituras, obtén GET /api/csrf, conserva la cookie de sesión y envía el valor token en la cabecera indicada por headerName. En rutas protegidas, envía también HTTP Basic con el email y la contraseña en cada petición. Usa HTTPS fuera del entorno local. La sesión del token CSRF no conserva la autenticación.

## Permisos

| Recurso u operación | Perfiles |
| --- | --- |
| Obtener token CSRF y registrar cliente | Público |
| Consultar productos | CLIENTE, VETERINARIO y ADMIN |
| Agendar cita | CLIENTE para su propia mascota, VETERINARIO y ADMIN |
| Consultar y gestionar citas, mascotas y expedientes | VETERINARIO y ADMIN |
| Eliminar mascota o expediente | ADMIN |
| Administrar usuarios, ventas, inventario, notificaciones y recompensas | ADMIN |

La cita se cancela marcando el estado Cancelada. La comprobación de disponibilidad usa la misma fecha y hora de inicio. El servicio de ventas acepta identificadores distintos y una unidad por producto. La suite HTTP verifica H2. Las pruebas de simultaneidad y el comportamiento del motor MySQL son próximos pasos.

