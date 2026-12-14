package top.ourisland.creepersiarena.api.economy.cosmetic

interface IParticleCosmetic : ICosmetic {

    fun schedule(): ParticleSchedule

    fun spawn(context: ParticleCosmeticContext)

}
