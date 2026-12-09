package com.example.store_app.models

import com.example.store_app.models.remote.CheckoutLineDto
import com.example.store_app.models.remote.CheckoutRequestDto
import com.example.store_app.models.remote.OrderApi
import com.example.store_app.models.remote.ShippingAddressDto
import com.example.store_app.models.remote.safeApiCall
import com.example.store_app.models.remote.toDomain

/** Pas de cache ici : une commande et son état de paiement doivent toujours être à jour. */
class RemoteOrderRepository(private val api: OrderApi) : OrderRepository {

    override suspend fun checkout(items: List<CartItem>, address: ShippingAddress) = safeApiCall {
        api.checkout(
            CheckoutRequestDto(
                // Seuls l'identifiant et la quantité partent : le serveur ne fait pas confiance aux prix du téléphone.
                items = items.map { CheckoutLineDto(it.productId, it.quantity) },
                shippingAddress = ShippingAddressDto.from(address),
            ),
        ).toDomain()
    }

    override suspend fun getOrder(id: String) = safeApiCall { api.getOrder(id).toDomain() }
}
