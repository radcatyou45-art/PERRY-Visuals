/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,jsx}"],
  theme: {
    extend: {
      colors: {
        pv: {
          bg: "#0D0E12",
          panel: "#15171E",
          panel2: "#191C25",
          line: "#232631",
          gold: "#FFCA28",
          green: "#2ECC71",
          muted: "#858A9A"
        }
      },
      boxShadow: {
        gold: "0 0 28px rgba(255, 202, 40, .15)"
      }
    }
  },
  plugins: []
};
