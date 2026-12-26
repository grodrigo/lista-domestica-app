package ar.com.listadomestica.live

/**
 * Palabras para las invitaciones, sin acentos. Son las de BIP-39 en español (licencia MIT), que ya
 * vienen elegidas para no confundirse entre sí. Se quitaron las desagradables, las corporales, las de
 * religión, política o violencia, y las que sin acento o sin eñe dicen otra cosa.
 * Quitar una deja sin efecto las invitaciones vigentes que la usen.
 */
internal val WORDS: List<String> = """
abaco abeja abierto abono abrazo abrir abuelo academia acceso accion aceite acelga acento aceptar
acido aclarar activo acto actriz actuar acudir acuerdo admitir adoptar adorno aereo aficion afinar
afirmar agil agosto agregar agua agudo aguila aguja ahorro aire aislar ajedrez ajeno ajuste alambre
alba album aldea alegre alejar alerta aleta alfiler alga algodon aliado aliento alivio alma almeja
almibar altar alteza alto altura alumno amable amante amapola ambar ambito ameno amigo amistad amor
amparo amplio ancho anciano ancla anden angulo anillo animo anotar antena antiguo antojo anual
anuncio aparato apetito apio aporte apoyo aprender aprobar arar arbol arbusto archivo arco ardilla
arduo area aries armonia arnes aroma arpa arreglo arroz arte artista ascenso asegurar aseo asiento
asistir asombro aspero astilla astro astuto asunto atajo atico atleta atomo atraer atun audio auge
aula aumento autor avance avellana avena avestruz avion aviso ayer ayuda ayuno azafran azucar azufre
azul bahia baile bajar balanza balcon balde bambu banco barco barniz baston bateria batuta baul
bazar bebe bebida besar beso blanco bloque blusa bocina boda bodega boina bola bolero bolsa bondad
bonito bono bonsai borde borrar bosque bote botin boveda bravo brazo breve brillo brinco brisa broca
broma bronce buceo bucle bueno bufanda buho burbuja buscar butaca caballo cabeza cabina cabra cacao
cadena cafe caiman caja cajon calamar calcio caldo calidad calle calma calor cama cambio camello
camino campo candil canela canguro canica canto caoba capaz capitan capucha cara carbon carne
carpeta carro carta casa casco casero castor catorce catre caudal cebolla cedro celebre celula
cemento centro cerca cereza cero certeza cesped cetro chaleco champu chapa charla chico chiste choza
chuleta ciclon cielo cien cifra cima cinco cine cinta cipres circo ciruela cisne cita ciudad claro
clase clave cliente clima cobre coccion cocina coco codigo cofre cohete cojin colcha colegio colina
collar columna comer comida comodo compra conde conocer consejo contar copa copia corazon corbata
corcho cordon corona correr cosmos crater crecer crema cromo cronica croqueta cuadro cuarto cuatro
cubo cubrir cuchara cuello cuento cuerda cuesta cueva cuidar cumbre cumplir cuna cuneta cupon cupula
curioso curso curva dama danza datil decir definir delfin dental deporte derecho desayuno desfile
destino detalle detener diadema diamante diana diario dibujo dictar diente diez digno dinero directo
dirigir disco disfraz diva doble doce domingo donar dorado dorso dragon ducha dulce duque ebano
ecuador edicion edificio editor educar efecto eficaz ejemplo elefante elegir elemento elevar elipse
elixir elogio emocion empate empleo empresa encargo enchufe enero enigma enlace enorme ensayo entero
envase envio epoca equipo erizo escala escena escolar escribir esencia esfera esfuerzo espejo espuma
esqui estar estilo estufa etapa eterno evaluar evento evitar exacto examen existir exito experto
explicar exponer fabrica fabula fachada facil factor faja falda fama familia famoso faraon farmacia
farol fase fauna favor febrero fecha feliz feria fertil fervor festin fiable fibra ficcion ficha
fideo fiel fiesta figura fijar fijo fila filete filtro finca flauta flecha flor flota fluir flujo
fluor foca fogata fogon folio folleto fondo forma forro fortuna forzar foto fragil franja frase
fresa frio frito fruta fuente funcion funda furgon futbol futuro gacela gaita gala galeria gallo
gamba ganar gancho ganga ganso garaje garza gasolina gato gavilan gemelo gente geranio gerente gesto
gigante gimnasio giro glaciar globo gloria goma gorila gorra gota grada grafico grano gratis grillo
gris grua grupo guante guardia guia guiso guitarra gustar habil hablar hacer hada hallar hamaca
harina hecho helado helio hermano heroe hielo hierro hijo himno historia hoguera hoja hora hormiga
horno hueco huerta huevo humedo humilde icono ideal idioma idolo iglu ilusion imagen iman impulso
indice informe ingenio inicio insecto instante interes invierno iris isla islote jabon jamon jarabe
jardin jarra jazmin jefe jornada joven joya jueves jugador jugo juguete junco jungla junio juntar
jupiter kilo koala lado lagarto laguna lamina lampara lana lancha langosta lapiz lata laurel lavar
lazo leche lector leer legion legumbre leon leopardo letra leve leyenda libertad libro lidiar lienzo
liga ligero lima limon limpio lince lindo linea lingote lino linterna liquido liso lista litera
litro llama llave llegar llenar llevar llover lluvia lobo locion logica logro lonja lucir lugar luna
lunes lupa lustro maceta madera madre maduro maestro magia mago maiz maleta mama mambo manga manjar
manta mapa maquina marco marfil margen marron martes marzo materia matiz maximo mayor mazorca mecha
medalla medio mejor melon memoria menor mensaje mente menu mercado merengue meson meta metodo metro
mezcla miel miembro miga milagro millon mimo minero minimo minuto mirar mismo mitad mochila mocion
moda modelo molino momento monarca moneda monto morsa mostrar mover mozo mueble muestra mula mundo
mural muro museo musgo musica nadar naipe naranja narrar natal natural naval nave navidad nectar
neon neto nevar nevera nido niebla nieto nitido nivel nobleza noche nomina noria norma norte nota
noticia novela novio nube nucleo nudo nueve nuez numero nutria oasis obra observar obtener oceano
ochenta ocho ocio octavo octubre odisea oeste oferta oficio ofrecer oido oleada olfato olivo olla
olmo olvido onda opcion opera opinar orador oral orbita orden oreja oriente origen orilla orquesta
oruga ostra otro oveja oxigeno oyente ozono padre paella pagina pago pais pajaro palabra paleta
palma paloma panal pantera papa papel papilla paquete parar parpado parque parrafo parte pasar paseo
paso pasta patio pausa pauta pavo payaso peaton pecera pedal peine pepino pera percha perfil perico
perla permiso pesca petalo pichon piedra pieza pijama pilar piloto pimienta pino pintor pinza
piscina piso pista pizca placa plan plata playa plaza pluma plural poco podio poema poesia poeta
polen pollo pomada pomelo pomo porcion portal posada posible potro pozo prado precoz pregunta premio
prensa principe proa proceso producto profesor programa promesa pronto propio proximo prueba publico
puchero pueblo puerta puesto pulir punto queso quieto quimica rabano raiz rama rampa rancho rapido
rasgo rayo reaccion realidad rebote receta recoger recreo recto recurso redondo reducir reflejo
reforma refran refugio regalo regir regla regreso reino reja relato relieve relleno reloj remar
remedio remo repetir reposo rescate respeto resumen retorno retrato reunir revista rico rincon
riqueza risa ritmo roble roce rociar rodar rodeo rodilla rojo romero ronda ropa ropero rosa rosca
rotar rubi rueda rumbo ruta rutina sabado sabio sagaz sala salero salmon salon salsa salto salud
samba sandia sapo sardina sarten sastre saxofon seccion seguir seis sello selva semana semilla senda
sensor sesenta sesion seta setenta sidra siesta siete siglo signo silaba silbar silencio silla
simbolo sirena sistema sitio situar socio sodio solapa solido soltar solucion sombra sonido sonoro
sonrisa sopa soplar soporte sorpresa sorteo sotano suave suelo suerte suponer tabique tabla taco
talco talento talon tambor tango tapa tapete taquilla tarde tarea tarifa tarjeta tarro tarta tauro
taza tazon teatro techo tecla tecnica tejado tejer tejido tela telefono tema tenaz tenis teoria
ternura tesoro tetera texto tiburon tiempo tienda tierra tigre tijera tilde timbre tinta tira titere
titulo tiza toalla tobillo tocino toldo tono torneo torre tortuga trabajo tractor traje trato trebol
treinta tren tres trigo triunfo trofeo tronco trote trufa tuberia tubo tunel tunica turbina turismo
turno umbral unidad unir universo urbano urbe utopia vajilla vale valle valor valvula variar vaso
vecino vector vehiculo veinte vela velero veloz venta venus verano verbo verde vereda verja verso
viaje vibrar vida video vidrio viejo viernes vigor villa vinagre vino violin visor vispera vista
vitamina vivaz vivero vivo volcan volumen volver vuelo yate yeso yodo yoga yogur zafiro zapato zumo
zurdo
""".trim().split(Regex("\\s+"))
