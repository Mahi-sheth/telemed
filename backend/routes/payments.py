from flask import Blueprint, request, jsonify
from config import get_db_connection
from middleware.auth import token_required

bp = Blueprint('payments', __name__, url_prefix='/api/payments')


@bp.route('/sync', methods=['POST'])
@token_required
def sync_payment():
    """Mirror a successful Spring payment into the MySQL dashboard database."""
    try:
        data = request.get_json() or {}
        payment_id = data.get('paymentId')
        patient_id = data.get('patientId')
        consultation_id = data.get('consultationId')
        amount = data.get('amount')

        if not all([payment_id, patient_id, consultation_id, amount]):
            return jsonify({'error': 'paymentId, patientId, consultationId, and amount are required'}), 400

        conn = get_db_connection()
        cursor = conn.cursor()
        cursor.execute('SELECT id FROM payments WHERE gateway_txn_id = %s', (payment_id,))
        existing = cursor.fetchone()
        if existing:
            cursor.close()
            conn.close()
            return jsonify({'id': existing['id'], 'status': 'success', 'alreadySynced': True}), 200

        cursor.execute(
            '''INSERT INTO payments
               (consultation_id, patient_id, amount, type, gateway, gateway_txn_id, status, paid_at)
               VALUES (%s, %s, %s, 'consultation', 'upi', %s, 'success', NOW())''',
            (consultation_id, patient_id, amount, payment_id)
        )
        cursor.execute(
            '''INSERT INTO notifications (user_id, type, title, body)
               SELECT id, 'push', %s, %s FROM users WHERE id = %s''',
            ('Payment successful', f'Payment of ${amount} was received for appointment {consultation_id}.', request.user['id'])
        )
        cursor.execute(
            '''INSERT INTO notifications (user_id, type, title, body)
               SELECT id, 'push', %s, %s FROM users WHERE role = 'admin' ''',
            ('Payment received', f'Payment of ${amount} was received for appointment {consultation_id}.')
        )
        cursor.execute(
            '''INSERT INTO activity_logs (user_id, icon_color, activity_text)
               VALUES (%s, 'd-g', %s)''',
            (request.user['id'], f'Payment received for appointment {consultation_id}')
        )
        conn.commit()
        payment_row_id = cursor.lastrowid
        cursor.close()
        conn.close()
        return jsonify({'id': payment_row_id, 'status': 'success', 'alreadySynced': False}), 201
    except Exception as err:
        return jsonify({'error': 'Database error', 'message': str(err)}), 500