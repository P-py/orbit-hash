# Imagem para renderizar a apresentação: Manim Community (com LaTeX) e Manim Slides.
# O Manim Slides 5.7 ainda não é compatível com o Manim 0.22, por isso a imagem fica no 0.19.
FROM manimcommunity/manim:v0.19.0

USER root
RUN python -m pip install --no-cache-dir manim-slides==5.7.0
USER manimuser
