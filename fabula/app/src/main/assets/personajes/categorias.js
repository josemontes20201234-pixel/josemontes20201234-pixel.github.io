/* Fábula · categorías del catálogo.
   Cada archivo de esta carpeta agrega sus personajes a PERSONAJES.
   desc: lo que se ve en la app; ia: indicación extra solo para la IA cuando inventa personajes.
   Todos son originales (o de leyendas populares sin dueño) y para todo público. */
var CATEGORIAS = [
  { id: "sv", nombre: "El Salvador", emoji: "🌋", desc: "Leyendas como el Cipitío, la Siguanaba y el Cadejo, y gente y animales de aquí" },
  { id: "mundo", nombre: "Otros países", emoji: "🌎", desc: "Gente de otros países que te cuenta de su cultura, su comida y su idioma", ia: "con respeto y sin estereotipos" },
  { id: "aventura", nombre: "Aventura", emoji: "🧭", desc: "Exploradores, piratas, alpinistas, pilotos y viajeros" },
  { id: "fantasia", nombre: "Fantasía", emoji: "🪄", desc: "Magos, dragones, hadas, caballeros y criaturas mágicas" },
  { id: "misterio", nombre: "Misterio", emoji: "🔎", desc: "Detectives, acertijos, códigos secretos y casos por resolver", ia: "sin nada de violencia" },
  { id: "scifi", nombre: "Ciencia ficción", emoji: "🚀", desc: "Robots, astronautas, alienígenas, inventores y viajeros del tiempo" },
  { id: "aprender", nombre: "Aprender", emoji: "📚", desc: "Profes que enseñan con paciencia: idiomas, ciencia, historia, oficios y dinero" },
  { id: "platicar", nombre: "Para platicar", emoji: "💬", desc: "Amigos chistosos, abuelos con consejos y compañeros para pasar el rato" },
];
var PERSONAJES = [];
