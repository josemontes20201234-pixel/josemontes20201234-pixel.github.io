/* Diseño de merakibarbershop.com (inicio y contacto), sacado del sistema de diseño de Stitch
   «Dark Editorial Luxury»: fondo café oscuro, dorado cepillado, Bodoni Moda + Raleway + JetBrains Mono.
   Genera meraki/diseno.css. Para volver a generarlo (desde esta carpeta):
     npm i -D tailwindcss@3
     npx tailwindcss -c tailwind.config.js -i entrada.css -o ../../meraki/diseno.css --minify */
module.exports = {
  content: [
    "../../meraki/index.html",
    
    "../../meraki/contacto/index.html",
    "../../meraki/meraki.js",
  ],
  theme: {
    extend: {
      colors: {
        "dark-primary": "#F2CA50",
        "dark-on-primary": "#3C2F00",
        "dark-primary-container": "#D4AF37",
        "dark-on-primary-container": "#554300",
        "dark-secondary": "#DAC58D",
        "dark-secondary-container": "#544519",
        "dark-on-secondary-container": "#C8B37D",
        "dark-error": "#FFB4AB",
        "dark-surface": "#16130F",
        "dark-surface-bright": "#3C3934",
        "dark-surface-container-lowest": "#100E0A",
        "dark-surface-container-low": "#1E1B17",
        "dark-surface-container": "#221F1B",
        "dark-surface-container-high": "#2D2925",
        "dark-surface-container-highest": "#383430",
        "dark-on-surface": "#E9E1DA",
        "dark-on-surface-variant": "#D0C5AF",
        "dark-outline": "#99907C",
        "dark-outline-variant": "#4D4635",
        "abierto": "#7FCB95",
      },
      fontFamily: {
        display: ['"Bodoni Moda"', '"Bodoni 72"', "Didot", "serif"],
        headline: ['"Bodoni Moda"', '"Bodoni 72"', "Didot", "serif"],
        title: ['"Raleway"', "system-ui", "sans-serif"],
        body: ['"Raleway"', "system-ui", "sans-serif"],
        label: ['"Raleway"', "system-ui", "sans-serif"],
        mono: ['"JetBrains Mono"', "ui-monospace", "monospace"],
      },
      fontSize: {
        "display-lg": ["44px", { lineHeight: "48px", letterSpacing: "-0.5px", fontWeight: "700" }],
        "display-lg-mobile": ["32px", { lineHeight: "36px", letterSpacing: "-0.25px", fontWeight: "700" }],
        "headline-lg": ["36px", { lineHeight: "42px", letterSpacing: "-0.25px", fontWeight: "600" }],
        "headline-lg-mobile": ["28px", { lineHeight: "34px", letterSpacing: "-0.25px", fontWeight: "600" }],
        "headline-md": ["24px", { lineHeight: "30px", letterSpacing: "0px", fontWeight: "600" }],
        "title-lg": ["18px", { lineHeight: "24px", letterSpacing: "0px", fontWeight: "600" }],
        "title-md": ["16px", { lineHeight: "22px", letterSpacing: "0.1px", fontWeight: "600" }],
        "body-lg": ["16px", { lineHeight: "24px", letterSpacing: "0.15px", fontWeight: "400" }],
        "body-md": ["14px", { lineHeight: "21px", letterSpacing: "0.15px", fontWeight: "400" }],
        "label-lg": ["14px", { lineHeight: "20px", letterSpacing: "0.2px", fontWeight: "600" }],
        "label-sm": ["12px", { lineHeight: "16px", letterSpacing: "0.3px", fontWeight: "500" }],
        "mono-lg": ["20px", { lineHeight: "26px", letterSpacing: "-0.2px", fontWeight: "600" }],
        "mono-md": ["15px", { lineHeight: "20px", letterSpacing: "0px", fontWeight: "600" }],
      },
      spacing: {
        "gutter-xs": "4px",
        "gutter-sm": "8px",
        "gutter-md": "16px",
        "gutter-lg": "24px",
        "gutter-xl": "32px",
        section: "40px",
        "page-margin": "20px",
      },
      borderRadius: { sm: "4px", DEFAULT: "8px", md: "12px", lg: "16px", full: "9999px" },
      transitionDuration: { "state-change": "100ms", "surface-enter": "220ms", "surface-exit": "150ms" },
      transitionTimingFunction: {
        "state-change": "ease-out",
        "surface-enter": "cubic-bezier(0.2, 0, 0, 1)",
        "surface-exit": "cubic-bezier(0.3, 0, 1, 1)",
      },
      maxWidth: { prose: "62ch" },
    },
  },
  plugins: [],
};
