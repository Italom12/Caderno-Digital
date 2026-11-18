package com.app.cadernodigital.core.model

import java.io.File

/**
 * O vídeo de um cartão de vídeo na página. O cartão é uma [ImageItem] comum (a miniatura do
 * primeiro quadro, com o botão de tocar e a duração já desenhados nela) que carrega este vídeo
 * em [ImageItem.video]: assim ele se move, redimensiona, copia e exporta como qualquer imagem, e
 * um leitor antigo que não conhece o campo mostra só a miniatura.
 *
 * [file] é o vídeo como veio (nunca recodificado), numa pasta temporária do app como as imagens;
 * [ext] é o formato dentro do pacote da nota ("mp4", "webm"…) e [durationMs] a duração.
 * Imutável e compartilhável entre cópias, como [ImageData].
 */
class VideoData(
    val file: File,
    val ext: String,
    val durationMs: Long,
)
