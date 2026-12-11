"""Llena una cuenta de CleanCash con datos de demostración realistas.

Crea ~6 meses de historial (más de 100 registros): sueldo quincenal, ingresos
extra, gastos fijos (renta, servicios, transporte, despensa, suscripciones),
gastos del día a día de cada mes, gastos únicos variados y metas de ahorro con
aportaciones.

La contraseña se pide en la terminal (no se guarda ni se muestra).

Uso:
    uv run python scripts/seed_demo.py --api https://<tu-backend>.vercel.app/api --email tu@correo.com

Nota: si lo ejecutas dos veces, los datos se duplican.
"""
import argparse
import getpass
import random
import sys
from datetime import date

import requests

# Catálogos (ver app/domain/aggregate/user)
DIARIO, SEMANAL, MENSUAL, QUINCENAL = 0, 1, 2, 3
GAS = dict(COMIDA=0, TRANSPORTE=1, SERVICIOS=2, INTERNET=3, ENTRETENIMIENTO=4, EDUCACION=5,
         SALUD=6, ROPA=7, DEUDAS=8, MASCOTAS=9, IMPUESTOS=10, OTROS=11)
ING = dict(SALARIO=0, BONOS=1, VENTAS=2, SERVICIOS=3, INTERESES=4, PREMIOS=5, APOYO=6, OTROS=7)


def months_ago(n: int, day: int = 1) -> date:
    t = date.today()
    y, m = t.year, t.month - n
    while m <= 0:
        m += 12
        y -= 1
    while m > 12:
        m -= 12
        y += 1
    return date(y, m, min(day, 28))


def main() -> None:
    # La consola de Windows puede no soportar UTF-8
    try:
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    except Exception:
        pass
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--api", required=True, help="URL de la API terminada en /api")
    p.add_argument("--email", required=True)
    args = p.parse_args()
    api = args.api.rstrip("/")
    password = getpass.getpass("Contraseña de CleanCash: ")

    s = requests.Session()
    r = s.post(f"{api}/users/login", json={"email": args.email, "password": password}, timeout=60)
    if not r.ok:
        sys.exit(f"No se pudo iniciar sesión ({r.status_code}): {r.text}")
    s.headers["Authorization"] = f"JWT {r.json()['jwt']}"
    ok = fail = 0

    def post(path: str, data: dict, label: str):
        nonlocal ok, fail
        resp = s.post(f"{api}{path}", json=data, timeout=60)
        if resp.ok:
            ok += 1
            print(f"  [OK] {label}")
        else:
            fail += 1
            print(f"  [ERROR] {label}: {resp.status_code} {resp.text[:160]}")
        return resp

    def tx(kind, title, amount, concept, start, *, period=None, end=None, desc=""):
        data = {"title": title, "amount": amount, "concept": concept, "start_date": start.isoformat(),
                "is_unique": period is None, "description": desc or title}
        if period is not None:
            data["period"] = period
            if end:
                data["end_date"] = end.isoformat()
        return post(f"/transactions/{kind}/", data, f"{'Gasto' if kind == 'bills' else 'Ingreso'}: {title}")

    today = date.today()
    print("Ingresos")
    tx("incomes", "Sueldo", 11250, ING["SALARIO"], months_ago(6, 15), period=QUINCENAL, desc="Pago quincenal de nómina")
    tx("incomes", "Apoyo familiar", 1000, ING["APOYO"], months_ago(6, 1), period=MENSUAL, end=date(today.year, 12, 31), desc="Apoyo mensual hasta fin de año")
    tx("incomes", "Intereses cuenta de ahorro", 85, ING["INTERESES"], months_ago(5, 28), period=MENSUAL, desc="Rendimiento mensual")
    for d, title, amt, c, desc in [
        (months_ago(5, 20), "Landing page para cliente", 3500, ING["SERVICIOS"], "Proyecto freelance"),
        (months_ago(4, 30), "Bono de desempeño", 2000, ING["BONOS"], "Bono semestral"),
        (months_ago(3, 12), "Venta de bicicleta usada", 1800, ING["VENTAS"], "Marketplace"),
        (months_ago(2, 8), "App para restaurante", 6000, ING["SERVICIOS"], "Proyecto freelance"),
        (months_ago(1, 22), "Rifa de la oficina", 500, ING["PREMIOS"], "Premio"),
        (months_ago(6, 25), "Venta de ropa usada", 650, ING["VENTAS"], "Bazar en línea"),
        (months_ago(5, 6), "Clases de regularización", 1200, ING["SERVICIOS"], "Matemáticas a secundaria"),
        (months_ago(4, 14), "Reembolso de gastos médicos", 900, ING["OTROS"], "Aseguradora"),
        (months_ago(3, 26), "Mantenimiento de computadoras", 1500, ING["SERVICIOS"], "Freelance"),
        (months_ago(2, 18), "Venta de videojuegos", 1100, ING["VENTAS"], "Marketplace"),
        (months_ago(1, 9), "Aguinaldo adelantado", 4000, ING["BONOS"], "Prestación"),
        (months_ago(1, 27), "Diseño de logotipo", 1800, ING["SERVICIOS"], "Freelance"),
        (months_ago(0, 1), "Regalo de cumpleaños", 700, ING["OTROS"], "Familia"),
    ]:
        if d <= today:
            tx("incomes", title, amt, c, d, desc=desc)

    print("Gastos recurrentes")
    tx("bills", "Renta del cuarto", 4500, GAS["SERVICIOS"], months_ago(6, 1), period=MENSUAL, desc="Renta mensual")
    tx("bills", "Luz y agua", 450, GAS["SERVICIOS"], months_ago(6, 5), period=MENSUAL, desc="Servicios básicos")
    tx("bills", "Internet y celular", 399, GAS["INTERNET"], months_ago(6, 10), period=MENSUAL, end=months_ago(-6, 10), desc="Plan de 12 meses")
    tx("bills", "Despensa", 850, GAS["COMIDA"], months_ago(6, 2), period=SEMANAL, desc="Súper semanal")
    tx("bills", "Tarjeta de transporte", 300, GAS["TRANSPORTE"], months_ago(6, 1), period=QUINCENAL, desc="Metro y Metrobús")
    tx("bills", "Streaming", 219, GAS["ENTRETENIMIENTO"], months_ago(5, 3), period=MENSUAL, desc="Suscripción mensual")
    tx("bills", "Croquetas del gato", 380, GAS["MASCOTAS"], months_ago(4, 1), period=MENSUAL, desc="Alimento")
    gym = tx("bills", "Gimnasio", 550, GAS["SALUD"], months_ago(5, 1), period=MENSUAL, desc="Membresía (cancelada)")

    print("Gastos únicos")
    for d, title, amt, c in [
        (months_ago(6, 18), "Tenis para correr", 1450, GAS["ROPA"]),
        (months_ago(5, 9), "Cumpleaños de mamá", 900, GAS["OTROS"]),
        (months_ago(5, 24), "Concierto", 1350, GAS["ENTRETENIMIENTO"]),
        (months_ago(4, 6), "Curso de inglés", 1800, GAS["EDUCACION"]),
        (months_ago(4, 19), "Cena con amigos", 680, GAS["COMIDA"]),
        (months_ago(3, 3), "Consulta dental", 600, GAS["SALUD"]),
        (months_ago(3, 21), "Pago de tarjeta de crédito", 2300, GAS["DEUDAS"]),
        (months_ago(2, 14), "Chamarra", 1100, GAS["ROPA"]),
        (months_ago(2, 27), "Libros de la escuela", 750, GAS["EDUCACION"]),
        (months_ago(1, 4), "Declaración anual", 400, GAS["IMPUESTOS"]),
        (months_ago(1, 16), "Cine y palomitas", 320, GAS["ENTRETENIMIENTO"]),
        (months_ago(1, 24), "Vacuna del gato", 450, GAS["MASCOTAS"]),
        (months_ago(1, 29), "Uber de madrugada", 210, GAS["TRANSPORTE"]),
        (months_ago(6, 27), "Reparación de celular", 850, GAS["OTROS"]),
        (months_ago(4, 27), "Lentes nuevos", 1600, GAS["SALUD"]),
        (months_ago(3, 15), "Regalo de aniversario", 750, GAS["OTROS"]),
        (months_ago(2, 5), "Inscripción al semestre", 1250, GAS["EDUCACION"]),
        (months_ago(2, 22), "Tenencia", 980, GAS["IMPUESTOS"]),
        (today, "Comida corrida", 95, GAS["COMIDA"]),
    ]:
        tx("bills", title, amt, c, d)

    print("Gastos del día a día")
    rnd = random.Random(2026)  # montos estables entre ejecuciones
    diarios = [
        (3, "Café y pan", 45, 90, GAS["COMIDA"]),
        (7, "Taxi", 90, 180, GAS["TRANSPORTE"]),
        (9, "Farmacia", 120, 350, GAS["SALUD"]),
        (12, "Comida en la escuela", 70, 140, GAS["COMIDA"]),
        (17, "Recarga de saldo extra", 50, 100, GAS["INTERNET"]),
        (20, "Antojos del fin de semana", 120, 260, GAS["ENTRETENIMIENTO"]),
        (23, "Papelería", 60, 180, GAS["EDUCACION"]),
    ]
    for n in range(6, -1, -1):
        mes = months_ago(n, 1).strftime("%m/%Y")
        for day, title, lo, hi, c in diarios:
            d = months_ago(n, day)
            if d <= today:
                tx("bills", f"{title} ({mes})", rnd.randrange(lo, hi + 1, 5), c, d, desc=title)

    # El gimnasio se da por terminado (ya inició, no tiene fecha de fin)
    if gym is not None and gym.ok:
        bills = s.get(f"{api}/transactions/bills/", timeout=60).json()
        g = next((b for b in bills if b["title"] == "Gimnasio"), None)
        if g:
            r = s.put(f"{api}/transactions/bills/finish/{g['id']}/", timeout=60)
            print(f"  [{'OK' if r.ok else 'ERROR'}] Gimnasio terminado")

    print("Metas")
    post("/goals/", {"title": "Viaje a Oaxaca", "amount": 9000, "start_date": months_ago(4, 1).isoformat(),
                     "end_date": date(today.year, 12, 20).isoformat(), "description": "Vacaciones de diciembre"}, "Meta: Viaje a Oaxaca")
    post("/goals/", {"title": "Fondo de emergencia", "amount": 500, "period": MENSUAL, "amount_period": 12,
                     "start_date": months_ago(5, 1).isoformat(), "description": "$500 al mes durante un año"}, "Meta: Fondo de emergencia")
    post("/goals/", {"title": "Audífonos nuevos", "amount": 2400, "start_date": months_ago(6, 1).isoformat(),
                     "description": "Audífonos con cancelación de ruido"}, "Meta: Audífonos nuevos")
    post("/goals/", {"title": "Laptop para la escuela", "amount": 15000, "start_date": months_ago(2, 1).isoformat(),
                     "description": "Laptop para el próximo semestre"}, "Meta: Laptop para la escuela")
    post("/goals/", {"title": "Ahorro semanal", "amount": 150, "period": SEMANAL, "amount_period": 20,
                     "start_date": months_ago(1, 1).isoformat(), "description": "Hábito de ahorro"}, "Meta: Ahorro semanal")
    post("/goals/", {"title": "Bicicleta", "amount": 6500, "start_date": months_ago(3, 1).isoformat(),
                     "description": "Para ir a la escuela"}, "Meta: Bicicleta")
    post("/goals/", {"title": "Regalos de Navidad", "amount": 300, "period": QUINCENAL, "amount_period": 10,
                     "start_date": months_ago(4, 1).isoformat(), "description": "$300 cada quincena"}, "Meta: Regalos de Navidad")

    goals = {g["title"]: g["id"] for g in s.get(f"{api}/goals/", timeout=60).json()}
    print("Aportaciones")
    for title, amounts in [
        ("Viaje a Oaxaca", [1500, 1500, 1000, 2000, 1000]),
        ("Fondo de emergencia", [500, 500, 500, 500, 500, 500]),
        ("Audífonos nuevos", [800, 800, 800]),       # se completa
        ("Laptop para la escuela", [2000, 1500, 2000, 1500]),
        ("Ahorro semanal", [150, 150, 150, 150]),
        ("Bicicleta", [1000, 1200, 800, 1500]),
        ("Regalos de Navidad", [300, 300, 300, 300, 300, 300]),
    ]:
        if title in goals:
            for a in amounts:
                post("/goals/payment/", {"id": goals[title], "amount": a}, f"{title}: ${a:,}")

    print(f"\nListo: {ok} registros creados, {fail} con error.")


if __name__ == "__main__":
    main()
