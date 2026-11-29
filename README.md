# Delta

App Android pessoal de planejamento de viagens: um cofre por país com pontos turísticos, trilhas, eventos e pesquisas, mais dados práticos de cada país (capital, moeda, visto, tomada, clima, feriados) buscados de APIs gratuitas.

Uso pessoal num Galaxy S24+, instalado por APK. Não é publicado na Play Store.

## Estado atual: fase 0

- Lista dos 250 países e territórios embutida no app, com busca em português, inglês ou código (JP, JPN).
- Tela básica de cada país (capital, idiomas, moeda, DDI, fronteiras).
- Tela **Testar APIs** (ícone de chave inglesa) que consulta cada fonte gratuita prevista e mostra se responde.

## Como instalar no celular

1. Abra a página [Releases](../../releases) do repositório no celular e baixe o `delta-x.y.apk` mais recente.
2. Se o Android bloquear, desative o **Bloqueador automático** em Configurações > Segurança e privacidade.
3. Abra o APK e permita "Instalar apps desconhecidos" para o navegador.
4. Para atualizar, instale a versão nova por cima. Os dados ficam.

APKs com `-teste` no nome são assinados com uma chave temporária: servem para testar, mas não atualizam por cima da versão oficial.

## Como o APK é gerado

O GitHub Actions compila o app a cada mudança (`.github/workflows/android.yml`). Na branch `main`, com a chave de assinatura configurada nos secrets do repositório, ele publica uma Release com o APK. Não é preciso Android Studio.

Secrets necessários: `DELTA_KEYSTORE_BASE64`, `DELTA_KEYSTORE_PASSWORD`, `DELTA_KEY_ALIAS`, `DELTA_KEY_PASSWORD`.

## Stack

Kotlin, Jetpack Compose, Material 3. Próximas fases: Room (banco local), MapLibre + OpenStreetMap, WorkManager.

## Fontes de dados

- Países: [world-countries](https://github.com/mledoze/countries) (licença ODbL), mesma base da REST Countries.
- APIs testadas: REST Countries, ExchangeRate-API (acesso aberto), Frankfurter, Passport Index dataset, Open-Meteo, Nager.Date, Wikipédia, Wikivoyage, Wikidata, Nominatim, Photon, OpenFreeMap.
