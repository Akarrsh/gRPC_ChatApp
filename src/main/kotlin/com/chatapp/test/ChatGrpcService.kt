package com.chatapp.test

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import org.springframework.grpc.server.service.GrpcService

@GrpcService
class ChatGrpcService(
    private val messages: MessageRepository,
) : ChatServiceGrpcKt.ChatServiceCoroutineImplBase() {

    private val broadcast = MutableSharedFlow<ChatMessage>(extraBufferCapacity = 64)

    override fun chat(requests: Flow<ChatMessage>): Flow<ChatMessage> = callbackFlow {
        val subscription = launch {
            broadcast.collect { trySend(it) }
        }
        val ingest = launch {
            requests.collect { msg ->
                messages.save(Message(sender = msg.sender, contents = msg.contents))
                broadcast.emit(msg)
            }
            close()
        }
        awaitClose {
            subscription.cancel()
            ingest.cancel()
        }
    }
}
