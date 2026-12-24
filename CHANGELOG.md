# Changelog

## 0.1.0 (2026-12-24)


### Features

* **admin:** list, ship, cancel and refund orders ([#13](https://github.com/GabiAntico/pc-parts-store/issues/13)) ([ef14390](https://github.com/GabiAntico/pc-parts-store/commit/ef14390d7f845e40d77c40536f0cc5cf7229cce5))
* **admin:** release the money held for a failed order ([#14](https://github.com/GabiAntico/pc-parts-store/issues/14)) ([8760b12](https://github.com/GabiAntico/pc-parts-store/commit/8760b12d95e060037ea9369eaa3fb7b03c352a05))
* **admin:** sign in to the back office ([#12](https://github.com/GabiAntico/pc-parts-store/issues/12)) ([11ae9d5](https://github.com/GabiAntico/pc-parts-store/commit/11ae9d5ed3c8646bf1312cab9f3127014b6e2ff5))
* **admin:** the back office's pages ([#15](https://github.com/GabiAntico/pc-parts-store/issues/15)) ([47f0946](https://github.com/GabiAntico/pc-parts-store/commit/47f0946ec4351d8736312210b7c70e532aa53ff2))
* **api:** add spring boot backend skeleton ([#2](https://github.com/GabiAntico/pc-parts-store/issues/2)) ([4a51767](https://github.com/GabiAntico/pc-parts-store/commit/4a51767bfc80237e2ab38411985b4656f6f0bfde))
* **cart:** add a browser cart priced by the backend ([#7](https://github.com/GabiAntico/pc-parts-store/issues/7)) ([da24d80](https://github.com/GabiAntico/pc-parts-store/commit/da24d8080d1fb8b6b274699a221d181bf42d3b66))
* **catalog:** add the catalog api and pages ([#6](https://github.com/GabiAntico/pc-parts-store/issues/6)) ([6cb9069](https://github.com/GabiAntico/pc-parts-store/commit/6cb9069cf8fed723ad5ae94e8648d5c3cf796f74))
* **checkout:** add the checkout and order pages ([#9](https://github.com/GabiAntico/pc-parts-store/issues/9)) ([307a3f8](https://github.com/GabiAntico/pc-parts-store/commit/307a3f864ac0642a44c673a45ba550b606981b6a))
* **checkout:** the order page follows a waiting order until its payment ends ([#11](https://github.com/GabiAntico/pc-parts-store/issues/11)) ([c092370](https://github.com/GabiAntico/pc-parts-store/commit/c09237075b2cf2b64dd68467b3fb5d9ac36b52bd))
* **ci:** add docker compose environment with the payment orchestrator ([#5](https://github.com/GabiAntico/pc-parts-store/issues/5)) ([479c876](https://github.com/GabiAntico/pc-parts-store/commit/479c8769620b40603851a229d51c29744671c03c))
* **orders:** place orders and pay for them through the orchestrator ([#8](https://github.com/GabiAntico/pc-parts-store/issues/8)) ([91c4b9f](https://github.com/GabiAntico/pc-parts-store/commit/91c4b9fa35707e51a4295adf8e85d12071dda59b))
* **payments:** receive the orchestrator's webhooks and ask again for unanswered orders ([#10](https://github.com/GabiAntico/pc-parts-store/issues/10)) ([dd19717](https://github.com/GabiAntico/pc-parts-store/commit/dd197176b40985c83befff94ae8ed8c5beab82ae))
* **web:** add angular frontend skeleton ([#4](https://github.com/GabiAntico/pc-parts-store/issues/4)) ([09598b6](https://github.com/GabiAntico/pc-parts-store/commit/09598b654eeb68be0a984ed3d46f4c7262b04f9b))


### Bug Fixes

* **webhooks:** take the events of one order that arrive together ([#16](https://github.com/GabiAntico/pc-parts-store/issues/16)) ([2222c31](https://github.com/GabiAntico/pc-parts-store/commit/2222c31ae8f36d36372b553b302a4e792c594f6b))
