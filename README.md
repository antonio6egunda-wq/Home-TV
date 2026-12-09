# Home-TV

Launcher para Android TV, em Java, com o design do ficheiro Penpot do projeto
(ecrã 1280×720): relógio e data, estado do Wi-Fi, dock de 4 favoritos, gaveta de
aplicações A–Z e um ecrã de Definições completo.

- **Package:** `com.editio.home`
- **Nome:** Home-TV
- **minSdk / targetSdk / compileSdk:** 25 (Android 7.1.x) / 25 / 25

## Funcionalidades

| Área | O que faz |
|---|---|
| Home | Relógio, data, estado do Wi-Fi (Ligado / Sem Internet / Desligado), papel de parede |
| Dock | 4 favoritos em banners 280×160; toque longo para abrir, substituir, remover, informações ou desinstalar |
| Gaveta | Todas as aplicações A–Z; abre com o botão Apps ou com BACK fecha |
| Rede & Internet | Ligar/desligar Wi-Fi, procurar redes, ligar (com palavra-passe), desligar, esquecer rede |
| Ecrã | Escolha do papel de parede |
| Aplicações | Lista as aplicações instaladas e abre-as |
| Armazenamento | Espaço real de `/data` e do armazenamento partilhado, lido com `StatFs` |
| Idioma | Troca o idioma global (requer privilégios de sistema) |
| Hora & Data | Fuso horário e data/hora (requerem privilégios de sistema) |
| Sobre | Versão do Android, API, modelo, build e IP |

## Requisitos de compilação

- JDK 11 (o Gradle 6.5 e o AGP 4.1.3 funcionam com JDK 8 ou 11)
- Android SDK com `platforms;android-25` e `build-tools;30.0.2`
- Gradle 6.5

Com o Android Studio, abra a pasta do projeto e faça *Sync*. O Studio trata do SDK
que faltar.

Por linha de comandos:

```bash
gradle :app:assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/`.

### Gradle wrapper

O repositório não inclui o `gradle-wrapper.jar` (ficheiro binário). Para o gerar uma vez:

```bash
gradle wrapper --gradle-version 6.5
```

Depois use `./gradlew :app:assembleDebug`. O workflow de CI não precisa do wrapper.

## Funções de sistema (privilegiadas)

Alterar o idioma, a data/hora, o fuso horário e desinstalar em silêncio exigem
permissões que o Android só concede a aplicações de sistema:

| Função | Permissão | Como funciona |
|---|---|---|
| Idioma | `CHANGE_CONFIGURATION` | `ActivityManagerNative` por reflexão |
| Data e hora | `SET_TIME` | `AlarmManager.setTime` |
| Fuso horário | `SET_TIME_ZONE` | `AlarmManager.setTimeZone` |
| Desinstalar em segundo plano | `DELETE_PACKAGES` | `PackageInstaller.uninstall` |

Para estas funções funcionarem:

1. A app tem de ser assinada com a **chave da plataforma** (a mesma do sistema).
2. Tem de ser instalada em `/system/priv-app/HomeTV/`.

Sem isso, a app continua a funcionar: o idioma e a hora mostram uma mensagem de falta
de permissão, e a desinstalação pede confirmação ao utilizador através do próprio sistema.

## Estrutura

```
app/src/main/
├── AndroidManifest.xml
├── assets/fonts/            Inter e Playfair Display (OFL)
├── java/com/editio/home/
│   ├── HomeActivity.java    Ecrã principal
│   ├── SettingsActivity.java Definições
│   ├── AppRepository.java   Aplicações, dock e preferências
│   ├── AppAdapter.java      Grelha da gaveta e desenho dos tiles
│   ├── WifiController.java  Wi-Fi com WifiManager
│   ├── StorageInfo.java     Armazenamento com StatFs
│   ├── SystemTools.java     Idioma, hora, fuso e desinstalação de sistema
│   ├── UninstallResultReceiver.java
│   ├── AppFonts.java        Carregamento de fontes a partir de assets
│   └── AppEntry.java
└── res/                     Layouts, drawables, papéis de parede e valores
```

## Licenças

As fontes Inter e Playfair Display têm licença SIL Open Font License (ver `app/src/main/assets/fonts/`).
Os papéis de parede são de terceiros e devem ser usados apenas para uso pessoal.
