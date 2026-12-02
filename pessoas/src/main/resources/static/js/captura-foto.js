document.addEventListener('DOMContentLoaded', function () {
    const estados = new Map();

    function pararCamera(estado) {
        if (estado.stream) {
            estado.stream.getTracks().forEach(track => track.stop());
            estado.stream = null;
        }
        estado.video.srcObject = null;
        estado.video.style.display = 'none';
        estado.captureButton.style.display = 'none';
        estado.cancelButton.style.display = 'none';
        estado.startButton.style.display = '';
    }

    function revogarPrevia(estado) {
        if (estado.previewObjectUrl) {
            URL.revokeObjectURL(estado.previewObjectUrl);
            estado.previewObjectUrl = null;
        }
    }

    function mensagemErroCamera(error) {
        if (window.isSecureContext === false || !navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            return 'A webcam exige HTTPS ou acesso por localhost. Se estiver acessando por IP ou outro dispositivo, abra o sistema por uma conexão HTTPS.';
        }
        if (error && error.name === 'NotAllowedError') {
            return 'A permissão da webcam foi negada. Autorize o uso da câmera nas permissões do navegador e confira também as permissões de privacidade do Windows.';
        }
        if (error && error.name === 'NotFoundError') {
            return 'Nenhuma webcam foi encontrada neste dispositivo.';
        }
        if (error && (error.name === 'NotReadableError' || error.name === 'AbortError')) {
            return 'A webcam está ocupada ou não pode ser aberta. Feche outros aplicativos que estejam usando a câmera e tente novamente.';
        }
        return 'Não foi possível acessar a webcam. Verifique a permissão do navegador, feche outros aplicativos que usem a câmera e tente novamente.';
    }

    async function abrirImagem(arquivo) {
        if (window.createImageBitmap) {
            try {
                const imagem = await createImageBitmap(arquivo);
                return {
                    imagem,
                    largura: imagem.width,
                    altura: imagem.height,
                    liberar: () => imagem.close()
                };
            } catch (error) {
                // Tenta a decodificação pelo elemento de imagem em navegadores com suporte parcial.
            }
        }

        return new Promise((resolve, reject) => {
            const url = URL.createObjectURL(arquivo);
            const imagem = new Image();
            imagem.onload = () => resolve({
                imagem,
                largura: imagem.naturalWidth,
                altura: imagem.naturalHeight,
                liberar: () => URL.revokeObjectURL(url)
            });
            imagem.onerror = () => {
                URL.revokeObjectURL(url);
                reject(new Error('Este formato de imagem não pode ser aberto pelo navegador.'));
            };
            imagem.src = url;
        });
    }

    function criarJpeg(canvas, qualidade) {
        return new Promise(resolve => canvas.toBlob(resolve, 'image/jpeg', qualidade));
    }

    async function converterParaJpeg(arquivo) {
        if (arquivo.size > 20 * 1024 * 1024) {
            throw new Error('A imagem selecionada deve ter no máximo 20 MB.');
        }
        if (arquivo.type && !arquivo.type.startsWith('image/')) {
            throw new Error('Selecione um arquivo de imagem.');
        }

        let imagem;
        try {
            imagem = await abrirImagem(arquivo);
        } catch (error) {
            throw new Error('O navegador não conseguiu abrir essa foto. Se ela estiver em HEIC/HEIF, converta-a para JPEG ou PNG e tente novamente.');
        }

        try {
            const maiorLado = Math.max(imagem.largura, imagem.altura);
            if (!maiorLado) throw new Error('A imagem está vazia ou danificada.');

            const canvas = document.createElement('canvas');
            const contexto = canvas.getContext('2d');
            if (!contexto) throw new Error('Não foi possível preparar a imagem neste navegador.');

            let escala = Math.min(1, 1600 / maiorLado);
            for (let tentativa = 0; tentativa < 5; tentativa++) {
                canvas.width = Math.max(1, Math.round(imagem.largura * escala));
                canvas.height = Math.max(1, Math.round(imagem.altura * escala));
                contexto.fillStyle = '#ffffff';
                contexto.fillRect(0, 0, canvas.width, canvas.height);
                contexto.drawImage(imagem.imagem, 0, 0, canvas.width, canvas.height);

                for (const qualidade of [0.9, 0.82, 0.74, 0.66]) {
                    const jpeg = await criarJpeg(canvas, qualidade);
                    if (jpeg && jpeg.size <= 5 * 1024 * 1024) {
                        return new File([jpeg], 'foto.jpeg', {type: 'image/jpeg'});
                    }
                }
                escala *= 0.8;
            }
            throw new Error('Não foi possível reduzir a foto para o limite de 5 MB. Selecione uma imagem menor.');
        } finally {
            imagem.liberar();
        }
    }

    document.querySelectorAll('[data-foto-widget]').forEach(widget => {
        const estado = {
            widget,
            video: widget.querySelector('[data-camera-video]'),
            preview: widget.querySelector('[data-photo-preview]'),
            canvas: widget.querySelector('[data-photo-canvas]'),
            input: widget.querySelector('[data-photo-input]'),
            startButton: widget.querySelector('[data-camera-start]'),
            captureButton: widget.querySelector('[data-camera-capture]'),
            cancelButton: widget.querySelector('[data-camera-cancel]'),
            fileButton: widget.querySelector('[data-file-select]'),
            message: widget.querySelector('[data-photo-message]'),
            stream: null,
            previewObjectUrl: null
        };
        estados.set(widget.id, estado);

        estado.preview.onerror = function () {
            estado.preview.style.display = 'none';
        };

        estado.startButton.addEventListener('click', async function () {
            estado.message.textContent = '';
            if (window.isSecureContext === false || !navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
                estado.message.textContent = mensagemErroCamera();
                return;
            }
            try {
                estado.stream = await navigator.mediaDevices.getUserMedia({
                    video: {facingMode: {ideal: 'user'}},
                    audio: false
                });
                estado.video.srcObject = estado.stream;
                estado.video.style.display = 'block';
                estado.preview.style.display = 'none';
                estado.startButton.style.display = 'none';
                estado.captureButton.style.display = '';
                estado.cancelButton.style.display = '';
                await estado.video.play();
            } catch (error) {
                pararCamera(estado);
                estado.message.textContent = mensagemErroCamera(error);
            }
        });

        estado.captureButton.addEventListener('click', function () {
            if (!estado.video.videoWidth || !estado.video.videoHeight) {
                estado.message.textContent = 'Aguarde a imagem da webcam aparecer antes de capturar.';
                return;
            }
            const fator = Math.min(1, 1280 / estado.video.videoWidth);
            estado.canvas.width = Math.round(estado.video.videoWidth * fator);
            estado.canvas.height = Math.round(estado.video.videoHeight * fator);
            estado.canvas.getContext('2d').drawImage(estado.video, 0, 0, estado.canvas.width, estado.canvas.height);
            estado.canvas.toBlob(function (blob) {
                if (!blob) {
                    estado.message.textContent = 'Não foi possível gerar a foto. Tente capturar novamente.';
                    return;
                }
                const arquivo = new File([blob], 'captura.jpeg', {type: 'image/jpeg'});
                const transferencia = new DataTransfer();
                transferencia.items.add(arquivo);
                estado.input.files = transferencia.files;
                revogarPrevia(estado);
                estado.previewObjectUrl = URL.createObjectURL(blob);
                estado.preview.src = estado.previewObjectUrl;
                estado.preview.style.display = 'block';
                estado.message.textContent = '';
                pararCamera(estado);
            }, 'image/jpeg', 0.85);
        });

        estado.cancelButton.addEventListener('click', function () {
            pararCamera(estado);
            estado.preview.style.display = estado.preview.getAttribute('src') ? 'block' : 'none';
        });

        estado.fileButton.addEventListener('click', function () {
            estado.input.click();
        });

        estado.input.addEventListener('change', async function () {
            estado.message.textContent = '';
            const arquivo = estado.input.files && estado.input.files[0];
            if (!arquivo) return;
            estado.message.textContent = 'Preparando a foto...';
            estado.fileButton.disabled = true;
            try {
                const jpeg = await converterParaJpeg(arquivo);
                const transferencia = new DataTransfer();
                transferencia.items.add(jpeg);
                estado.input.files = transferencia.files;
                pararCamera(estado);
                revogarPrevia(estado);
                estado.previewObjectUrl = URL.createObjectURL(jpeg);
                estado.preview.src = estado.previewObjectUrl;
                estado.preview.style.display = 'block';
                estado.message.textContent = '';
            } catch (error) {
                estado.input.value = '';
                estado.message.textContent = error.message || 'Não foi possível preparar essa foto. Selecione outra imagem.';
            } finally {
                estado.fileButton.disabled = false;
            }
        });

        widget.closest('form').addEventListener('submit', function () {
            pararCamera(estado);
        });
    });

    window.definirFotoExistente = function (widgetId, url) {
        const estado = estados.get(widgetId);
        if (!estado) return;
        pararCamera(estado);
        revogarPrevia(estado);
        estado.input.value = '';
        estado.message.textContent = '';
        estado.preview.removeAttribute('src');
        estado.preview.style.display = 'none';
        if (url) {
            estado.preview.src = url;
            estado.preview.style.display = 'block';
        }
    };

    window.pararCapturasNoModal = function (modalId) {
        const modal = document.getElementById(modalId);
        if (!modal) return;
        modal.querySelectorAll('[data-foto-widget]').forEach(widget => {
            const estado = estados.get(widget.id);
            if (estado) pararCamera(estado);
        });
    };
});