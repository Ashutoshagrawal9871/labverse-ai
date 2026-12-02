/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#17251f",
        moss: "#315b49",
        paper: "#f5f7f4",
        lime: "#d8f278",
      },
      fontFamily: {
        sans: ["Inter", "ui-sans-serif", "system-ui", "sans-serif"],
      },
      boxShadow: {
        card: "0 24px 80px rgba(29, 49, 39, 0.10)",
      },
    },
  },
  plugins: [],
};
