# Reporte NetPro — Actividad 1 (Metodología en cascada)

Proyecto LaTeX con el reporte de desarrollo de software para la
Universidad Veracruzana, basado en la plantilla 3921_Documento.

## Contenido
- `main.tex`         — Archivo fuente LaTeX (compila con pdflatex)
- `main.pdf`         — PDF ya compilado (28 páginas)
- `imagenes/`        — Carpeta con todas las figuras (24 imágenes)

## Compilar localmente
```bash
pdflatex main.tex
pdflatex main.tex   # segunda pasada para el índice
```

## Compilar en Overleaf
1. Sube todo el contenido de esta carpeta a un nuevo proyecto en
   https://overleaf.com (carga la carpeta completa, no solo main.tex).
2. Ajusta el compilador a `pdfLaTeX` en Settings.
3. Click en `Recompile`.

## Estructura del reporte
1. Portada (estilo Universidad Veracruzana)
2. Índice
3. Introducción
4. Desglose de temas:
   - Requerimientos (plan de negocio, 20 RF/RNF)
   - Diseño arquitectónico (3 capas)
   - Diseño UML (casos de uso, secuencia, clases)
   - Implementación (5 sprints, DSL, evidencias)
   - Pruebas (10 casos, defectos)
   - Mantenimiento (correctivo, adaptativo, perfectivo)
5. Descripción del artefacto de software
6. Evidencias de trabajo en equipo (4 reuniones)
7. Conclusión

## Equipo
- Yadid Asiel Soto Hernández — Arquitecto de Software
- Miguel Alejandro Damián Bumas — Programador
- José de Jesús Berman Islas — Ingeniero de Pruebas
- Julio César Gómez Cuéllar — Diseñador del Software
