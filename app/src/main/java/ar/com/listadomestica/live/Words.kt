package ar.com.listadomestica.live

/**
 * Palabras para las invitaciones, sin acentos. Son las de BIP-39 en español (licencia MIT), que ya
 * vienen elegidas para no confundirse entre sí, menos algunas que no quedan bien en una invitación.
 * Quitar una deja sin efecto las invitaciones vigentes que la usen.
 */
internal val WORDS: List<String> = """
abaco abdomen abeja abierto abogado abono abrazo abrir abuelo acabar academia acceso accion aceite
acelga acento aceptar acido aclarar acne acoger acoso activo acto actriz actuar acudir acuerdo
acusar adicto admitir adoptar adorno aduana adulto aereo afectar aficion afinar afirmar agil agitar
agosto agotar agregar agrio agua agudo aguila aguja ahorro aire aislar ajedrez ajeno ajuste alacran
alambre alarma alba album alcalde aldea alegre alejar alerta aleta alfiler alga algodon aliado
aliento alivio alma almeja almibar altar alteza altivo alto altura alumno alzar amable amante
amapola amasar ambar ambito ameno amigo amistad amor amparo amplio ancho anciano ancla andar anden
anemia angulo anillo animo anis anotar antena antiguo antojo anual anular anuncio anadir anejo ano
apagar aparato apetito apio aplicar apodo aporte apoyo aprender aprobar apuesta apuro arado arana
arar arbitro arbol arbusto archivo arco arder ardilla arduo area arido aries armonia arnes aroma
arpa arpon arreglo arroz arruga arte artista asa asado asalto ascenso asegurar aseo asesor asiento
asilo asistir asno asombro aspero astilla astro astuto asumir asunto atajo atar atento atico atleta
atomo atraer atroz atun audaz audio auge aula aumento ausente autor aval avance avaro ave avellana
avena avestruz avion aviso ayer ayuda ayuno azafran azar azote azucar azufre azul baba babor bache
bahia baile bajar balanza balcon balde bambu banco banda bano barba barco barniz barro bascula
baston basura batalla bateria batir batuta baul bazar bebe bebida bello besar beso bestia bicho bien
bingo blanco bloque blusa boa bobina bobo boca bocina boda bodega boina bola bolero bolsa bondad
bonito bono bonsai borde borrar bosque bote botin boveda bozal bravo brazo brecha breve brillo
brinco brisa broca broma bronce brote bruja brusco bruto buceo bucle bueno buey bufanda bufon buho
buitre bulto burbuja burla burro buscar butaca buzon caballo cabeza cabina cabra cacao cadena caer
cafe caida caiman caja cajon cal calamar calcio caldo calidad calle calma calor cama cambio camello
camino campo candil canela canguro canica canto cana canon caoba caos capaz capitan capote captar
capucha cara carbon carcel careta carga carino carne carpeta carro carta casa casco casero caspa
castor catorce catre caudal causa cazo cebolla ceder cedro celebre celoso celula cemento ceniza
centro cerca cereza cero cerrar certeza cesped cetro chacal chaleco champu chancla chapa charla
chico chiste chivo choque choza chuleta chupar ciclon ciego cielo cien cierto cifra cigarro cima
cinco cine cinta cipres circo ciruela cisne cita ciudad clamor clan claro clase clave cliente clima
clinica cobre coccion cochino cocina coco codigo codo cofre coger cohete cojin cojo cola colcha
colegio colgar colina collar colmo columna combate comer comida comodo compra conde conejo conga
conocer consejo contar copa copia corazon corbata corcho cordon corona correr coser cosmos costa
craneo crater crear crecer creido crema cria crimen cripta crisis cromo cronica croqueta crudo cruz
cuadro cuarto cuatro cubo cubrir cuchara cuello cuento cuerda cuesta cueva cuidar culebra culto
cumbre cumplir cuna cuneta cuota cupon cupula curar curioso curso curva cutis dama danza dar dardo
datil deber debil decada decir dedo defensa definir dejar delfin delgado demora denso dental deporte
derecho derrota desayuno deseo desfile desnudo destino desvio detalle detener deuda dia diablo
diadema diamante diana diario dibujo dictar diente dieta diez dificil digno dilema diluir dinero
directo dirigir disco diseno disfraz diva divino doble doce dolor domingo don donar dorado dormir
dorso dos dosis dragon ducha duda duelo dueno dulce duo duque durar dureza duro ebano echar eco
ecuador edad edicion edificio editor educar efecto eficaz eje ejemplo elefante elegir elemento
elevar elipse elite elixir elogio eludir embudo emitir emocion empate empeno empleo empresa enano
encargo enchufe encia enemigo enero enfado engano enigma enlace enorme enredo ensayo ensenar entero
entrar envase envio epoca equipo erizo escala escena escolar escribir escudo esencia esfera esfuerzo
espada espejo espia esposa espuma esqui estar este estilo estufa etapa eterno etica etnia evadir
evaluar evento evitar exacto examen exceso excusa exento exigir exilio existir exito experto
explicar exponer extremo fabrica fabula fachada facil factor faena faja falda fallo falso faltar
fama familia famoso faraon farmacia farol farsa fase fatiga fauna favor fax febrero fecha feliz
feria feroz fertil fervor festin fiable fianza fiar fibra ficcion ficha fideo fiebre fiel fiesta
figura fijar fijo fila filete filial filtro fin finca fingir finito firma flaco flauta flecha flor
flota fluir flujo fluor foca fogata fogon folio folleto fondo forma forro fortuna forzar fosa foto
fracaso fragil franja frase freir freno fresa frio frito fruta fuego fuente fuerza fuga fumar
funcion funda furgon futbol futuro gacela gafas gaita gajo gala galeria gallo gamba ganar gancho
ganga ganso garaje garza gasolina gastar gato gavilan gemelo gemir gen genero genio gente geranio
gerente germen gesto gigante gimnasio girar giro glaciar globo gloria gol golfo goloso golpe goma
gorila gorra gota goteo gozar grada grafico grano grasa gratis grave grieta grillo gripe gris grito
grosor grua grueso grumo grupo guante guapo guardia guia guino guion guiso guitarra gusano gustar
haber habil hablar hacer hacha hada hallar hamaca harina haz hazana hebilla hebra hecho helado helio
hembra herir hermano heroe hervir hielo hierro higado higiene hijo himno historia hocico hogar
hoguera hoja hombre hongo honor honra hora hormiga horno hostil hoyo hueco huelga huerta hueso huevo
huida huir humano humedo humilde humo hundir huracan hurto icono ideal idioma idolo iglesia iglu
igual ilegal ilusion imagen iman imitar impar imperio imponer impulso incapaz indice inerte informe
ingenio inicio inmenso inmune innato insecto instante interes intimo intuir inutil invierno iris
ironia isla islote jabali jabon jamon jarabe jardin jarra jaula jazmin jefe jeringa jinete jornada
joroba joven joya juerga jueves juez jugador jugo juguete junco jungla junio juntar jupiter jurar
justo juvenil juzgar kilo koala labio lacio lacra lado lagarto lagrima laguna laico lamer lamina
lampara lana lancha langosta lanza lapiz largo larva lastima lata latex latir laurel lavar lazo leal
leccion leche lector leer legion legumbre lejano lengua lento lena leon leopardo lesion letal letra
leve leyenda libertad libro licor lider lidiar lienzo liga ligero lima limite limon limpio lince
lindo linea lingote lino linterna liquido liso lista litera litio litro llaga llama llanto llave
llegar llenar llevar llorar llover lluvia lobo locion logica logro lombriz lomo lonja lote lucha
lucir lugar lujo luna lunes lupa lustro luz maceta macho madera madre maduro maestro mafia magia
mago maiz maldad maleta malla mama mambo mamut manco mando manejar manga maniqui manjar mano manso
manta manana mapa maquina mar marco marea marfil margen marido marmol marron martes marzo masa
mascara masivo materia matiz matriz maximo mayor mazorca mecha medalla medio medula mejilla mejor
melena melon memoria menor mensaje mente menu mercado merengue merito mes meson meta meter metodo
metro mezcla miel miembro miga mil milagro militar millon mimo mina minero minimo minuto miope mirar
misa miseria mismo mitad mito mochila mocion moda modelo moho mojar molde moler molino momento momia
monarca moneda monja monto mono morada morder moreno morro morsa mortal mosca mostrar motivo mover
movil mozo mucho mudar mueble muela muestra mujer mula muleta multa mundo muneca mural muro musculo
museo musgo musica muslo nacar nacion nadar naipe naranja nariz narrar nasal natal nativo natural
nausea naval nave navidad necio nectar negar negocio neon nervio neto neutro nevar nevera nicho nido
niebla nieto ninez nino nitido nivel nobleza noche nomina noria norma norte nota noticia novato
novela novio nube nuca nucleo nudillo nudo nuera nueve nuez nulo numero nutria oasis obispo objeto
obra obrero observar obtener obvio oca ocaso oceano ochenta ocho ocio ocre octavo octubre oculto
ocupar ocurrir odiar odisea oeste ofensa oferta oficio ofrecer ogro oido oir ojo ola oleada olfato
olivo olla olmo olor olvido ombligo onda onza opaco opcion opera opinar oponer optar optica opuesto
oracion orador oral orbita orca orden oreja organo orgia orgullo oriente origen orilla oro orquesta
oruga osadia oscuro osezno oso ostra otono otro oveja ovulo oxido oxigeno oyente ozono pacto padre
paella pagina pago pais pajaro palabra palco paleta palido palma paloma palpar pan panal panico
pantera panuelo papa papel papilla paquete parar parcela pared parir paro parpado parque parrafo
parte pasar paseo pasion paso pasta pata patio patria pausa pauta pavo payaso peaton pecera pecho
pedal pedir pegar peine pelar peldano pelea peligro pellejo pelo peluca pena pensar penon peon peor
pepino pequeno pera percha perder pereza perfil perico perla permiso perro persona pesa pesca pesimo
pestana petalo petroleo pez pezuna picar pichon pie piedra pierna pieza pijama pilar piloto pimienta
pino pintor pinza pina piojo pipa pirata pisar piscina piso pista piton pizca placa plan plata playa
plaza pleito pleno plomo pluma plural pobre poco poder podio poema poesia poeta polen policia pollo
polvo pomada pomelo pomo pompa poner porcion portal posada poseer posible poste potencia potro pozo
prado precoz pregunta premio prensa preso previo primo principe prision privar proa probar proceso
producto proeza profesor programa prole promesa pronto propio proximo prueba publico puchero pudor
pueblo puerta puesto pulga pulir pulmon pulpo pulso puma punto punal puno pupa pupila pure quedar
queja quemar querer queso quieto quimica quince quitar rabano rabo racion radical raiz rama rampa
rancho rango rapaz rapido rapto rasgo raspa rato rayo raza razon reaccion realidad rebano rebote
recaer receta rechazo recoger recreo recto recurso red redondo reducir reflejo reforma refran
refugio regalo regir regla regreso reino reir reja relato relevo relieve relleno reloj remar remedio
remo rencor rendir renta reparto repetir reposo reptil res rescate resina respeto resto resumen
retiro retorno retrato reunir reves revista rey rezar rico riego rienda riesgo rifa rigido rigor
rincon rinon rio riqueza risa ritmo rito rizo roble roce rociar rodar rodeo rodilla roer rojizo rojo
romero romper ron ronco ronda ropa ropero rosa rosca rostro rotar rubi rubor rudo rueda rugir ruido
ruina ruleta rulo rumbo rumor ruptura ruta rutina sabado saber sabio sable sacar sagaz sagrado sala
saldo salero salir salmon salon salsa salto salud salvar samba sancion sandia sanear sanidad sano
santo sapo saque sardina sarten sastre satan sauna saxofon seccion seco secreto sed seguir seis
sello selva semana semilla senda sensor senal senor separar sepia sequia ser serie sermon servir
sesenta sesion seta setenta severo sexo sexto sidra siesta siete siglo signo silaba silbar silencio
silla simbolo simio sirena sistema sitio situar sobre socio sodio sol solapa soldado soledad solido
soltar solucion sombra sondeo sonido sonoro sonrisa sopa soplar soporte sordo sorpresa sorteo sosten
sotano suave subir suceso sudor suegra suelo sueno suerte sujeto sultan sumar superar suplir suponer
supremo sur surco sureno surgir susto sutil tabaco tabique tabla tabu taco tacto tajo talar talco
talento talla talon tamano tambor tango tanque tapa tapete tapia tapon taquilla tarde tarea tarifa
tarjeta tarot tarro tarta tatuaje tauro taza tazon teatro techo tecla tecnica tejado tejer tejido
tela telefono tema temor templo tenaz tender tener tenis tenso teoria terapia terco termino ternura
terror tesis tesoro testigo tetera texto tez tibio tiburon tiempo tienda tierra tieso tigre tijera
tilde timbre timido timo tinta tio tipico tipo tira tiron titan titere titulo tiza toalla tobillo
tocar tocino todo toga toldo tomar tono topar tope toque torax torero tormenta torneo toro torpedo
torre torso tortuga tos tosco toser toxico trabajo tractor traer trafico trago traje tramo trance
trato trauma trazar trebol tregua treinta tren trepar tres tribu trigo tripa triste triunfo trofeo
trompa tronco tropa trote trozo truco trueno trufa tuberia tubo tuerto tunel tunica turbina turismo
turno tutor ubicar ulcera umbral unidad unir universo uno untar una urbano urbe urgente urna usar
usuario util utopia uva vaca vacio vacuna vagar vago vaina vajilla vale valido valle valor valvula
vampiro vara variar varon vaso vecino vector vehiculo veinte vela velero veloz vena vencer venda
vengar venir venta venus ver verano verbo verde vereda verja verso verter via viaje vibrar vida
video vidrio viejo viernes vigor vil villa vinagre vino vinedo violin viral virgo virtud visor
vispera vista vitamina viudo vivaz vivero vivir vivo volcan volumen volver voraz votar voto voz
vuelo vulgar yacer yate yegua yema yerno yeso yodo yoga yogur zafiro zanja zapato zarza zona zorro
zumo zurdo
""".trim().split(Regex("\\s+"))
