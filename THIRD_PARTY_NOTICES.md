# Third-party software

FestPro 1.0.0 is built on the components below. Licenses are those declared by each project at the versions
in use; check the project pages for the full texts before redistributing. This file is a notice, not legal advice.

| Component | Version | License |
|---|---|---|
| Spring Boot, Spring Framework, Spring Security, Spring Data | 4.2.0 family | Apache License 2.0 |
| Apache Tomcat (embedded) | 11.0.x | Apache License 2.0 |
| Hibernate ORM | 7.4.x | LGPL 2.1 (or later) |
| Flyway (core, MySQL) | 12.11.0 | Apache License 2.0 |
| Thymeleaf, attoparser, unbescape | 3.1.7 | Apache License 2.0 |
| Jackson (tools.jackson) | 3.x | Apache License 2.0 |
| Logback, SLF4J | 1.6.x / 2.x | EPL 1.0 / LGPL 2.1 (Logback); MIT (SLF4J) |
| Open HTML to PDF (`io.github.openhtmltopdf`) | 1.2.5 | LGPL 3 |
| Apache PDFBox, FontBox | 3.0.8 | Apache License 2.0 |
| MySQL Connector/J | 26.10.0 | GPL 2 with the Universal FOSS Exception |
| ANTLR 4 runtime | 4.13.2 | BSD 3-Clause |
| Jakarta XML Binding, Eclipse Angus | 4.x / 2.x | EDL 1.0 (BSD 3-Clause) |
| DejaVu Sans (bill font, `src/main/resources/fonts`) | | Bitstream Vera / DejaVu license (see `DejaVu-LICENSE.txt`) |
| MySQL Server image (`mysql:8.4`, Docker) | 8.4 | GPL 2 (run as a separate program, not linked into FestPro) |
| Eclipse Temurin JRE image (`eclipse-temurin:21-jre`) | 21 | GPL 2 with Classpath Exception |

Points to check before selling FestPro:
- **LGPL libraries** (Hibernate, Open HTML to PDF, Logback): they are used unmodified as separate jars, which the
  LGPL allows. The jars must stay replaceable, so the jar is shipped as it is built, without repackaging them.
- **MySQL Connector/J** is GPL 2 with the FOSS License Exception: fine for an open-source release, but a closed-source
  product needs either the exception's conditions or a commercial license from Oracle. Decide this with the buyer.
- **MySQL Server** runs as its own container; FestPro talks to it over the network and does not include it.
